package cn.chenxiky.iam.application;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.event.IdentityDisabledEvent;
import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.OutboxRepository;
import cn.chenxiky.iam.infrastructure.cache.TokenBlacklist;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * 应用服务：用例编排，不含业务规则（规则在聚合里）。
 *
 * <p>对应方案三个关键用例：
 * ① 供应商准入审批通过 → 建账号 + 最小权限（3.1⑤）
 * ② 钉钉审批联动 → 审批凭证翻译成授权（3.1⑦）
 * ③ 离职 → 禁用账号 + 发领域事件（3.1⑧）
 */
@Service
public class IdentityApplicationService {

    private final IdentityRepository identityRepository;
    private final OutboxRepository outboxRepository;
    private final TokenBlacklist tokenBlacklist;
    private final JwtTokenService jwtTokenService;

    public IdentityApplicationService(IdentityRepository identityRepository,
                                      OutboxRepository outboxRepository,
                                      TokenBlacklist tokenBlacklist,
                                      JwtTokenService jwtTokenService) {
        this.identityRepository = identityRepository;
        this.outboxRepository = outboxRepository;
        this.tokenBlacklist = tokenBlacklist;
        this.jwtTokenService = jwtTokenService;
    }

    /** ① 供应商准入：审批通过后在一个事务里建 Identity + binding + 最小权限。 */
    @Transactional
    public String createPartner(String name, String mobile, String vendorId, String approvalId) {
        if (identityRepository.findByIdpExternalId("local", mobile).isPresent()) {
            throw new BizException(409, "该手机号已绑定身份");
        }
        Identity identity = new Identity(
                "id-" + UUID.randomUUID(), IdType.PARTNER, name, mobile,
                vendorId, null, IdentityStatus.ACTIVE);
        identity.addBinding(new IdpBinding(
                "b-" + UUID.randomUUID(), identity.id(), "local", mobile, null));
        identity.grant(new AccessGrant(
                "g-" + UUID.randomUUID(), identity.id(), AccessGrant.DataScope.TENANT,
                "read,write", "full", "business", null, approvalId));
        identity.activate(approvalId);
        identityRepository.save(identity);
        flushEvents(identity);
        return identity.id();
    }

    /** ② 钉钉审批联动：审批凭证翻译成授权，审批单号写进 source 可回溯。 */
    @Transactional
    public void grantByApproval(String identityId, AccessGrant.DataScope scope,
                                String operations, String approvalId) {
        Identity identity = identityRepository.findById(identityId)
                .orElseThrow(() -> new BizException(404, "身份不存在"));
        identity.grant(new AccessGrant(
                "g-" + UUID.randomUUID(), identityId, scope,
                operations, "full", "business", null, approvalId));
        identityRepository.save(identity);
    }

    /**
     * ③ 离职禁用：改 status + 即时撤销 token + 发领域事件驱动权限回收。
     * 事件求时效（黑名单即时生效），outbox 求可靠（事件留痕供对账/下游）。
     */
    @Transactional
    public void disableEmployee(String identityId) {
        Identity identity = identityRepository.findById(identityId)
                .orElseThrow(() -> new BizException(404, "身份不存在"));
        identity.disable();
        identityRepository.save(identity);
        // 即时失效：撤销该身份此前签发的所有 token（TTL 覆盖最长 token 有效期）
        tokenBlacklist.revokeIdentity(identityId, Duration.ofSeconds(jwtTokenService.getExpireSeconds()));
        flushEvents(identity);
    }

    /**
     * ④ JIT 建账号（Just-In-Time Provisioning）：第三方登录首次进入、本地无身份时自动创建。
     * 飞书/钉钉回调拿到的 union_id 是权威标识：先按 (provider, unionId) 查 binding，
     * 命中则复用原身份（不产生重复账号）；未命中才建 Identity + binding + 最小只读权限。
     *
     * <p>员工默认 ACTIVE + 本部门只读起手；要交易权限走审批联动（grantByApproval），
     * 符合"未审批不给他交易权限"的口径。
     *
     * @return 命中或新建的身份 id
     */
    @Transactional
    public String provisionExternal(IdpProfile profile) {
        var existing = identityRepository.findByIdpExternalId(
                profile.provider().code(), profile.externalId());
        if (existing.isPresent()) {
            Identity hit = existing.get();
            if (!hit.getStatus().canTransact()) {
                throw new BizException(403, "账号不可登录，状态：" + hit.getStatus());
            }
            return hit.id();
        }
        // 主数据归一：同一自然人在不同渠道（钉钉/飞书/企微）unionId 不同，
        // 按手机号归并到既有身份（挂 binding），而不是重复建号——「一人一条主数据」的领域不变式。
        if (profile.mobile() != null && !profile.mobile().isBlank()) {
            String normalized = normalizeMobile(profile.mobile());
            var byMobile = identityRepository.findAll().stream()
                    .filter(i -> normalized.equals(normalizeMobile(i.getMobile())))
                    .findFirst();
            if (byMobile.isPresent()) {
                Identity hit = byMobile.get();
                if (!hit.getStatus().canTransact()) {
                    throw new BizException(403, "账号不可登录，状态：" + hit.getStatus());
                }
                hit.addBinding(new IdpBinding(
                        "b-" + UUID.randomUUID(), hit.id(), profile.provider().code(),
                        profile.externalId(), profile.externalOrgId()));
                // 对齐主数据（同步场景姓名可能更全），不动状态与已有授权
                identityRepository.save(hit);
                return hit.id();
            }
        }
        Identity identity = new Identity(
                "id-" + UUID.randomUUID(), IdType.EMPLOYEE, profile.name(), profile.mobile(),
                profile.externalOrgId(), null, IdentityStatus.ACTIVE);
        identity.addBinding(new IdpBinding(
                "b-" + UUID.randomUUID(), identity.id(), profile.provider().code(),
                profile.externalId(), profile.externalOrgId()));
        // 起手只读，交易权限靠审批联动授予——最小权限原则
        identity.grant(new AccessGrant(
                "g-" + UUID.randomUUID(), identity.id(), AccessGrant.DataScope.DEPT,
                "read", "masked", "business", null, "JIT-" + profile.provider().code()));
        identity.activate("JIT-" + profile.provider().code());
        identityRepository.save(identity);
        flushEvents(identity);
        return identity.id();
    }

    /** 手机号归一：去掉 +86 前缀与空格，跨渠道（钉钉裸号/飞书带国家码）对齐。 */
    private static String normalizeMobile(String raw) {
        if (raw == null) return null;
        String v = raw.replace(" ", "").replace("-", "");
        if (v.startsWith("+86")) v = v.substring(3);
        else if (v.startsWith("86") && v.length() == 13) v = v.substring(2);
        return v;
    }

    /**
     * ⑤ 手机号验证码登录的 JIT：新手机号建 PARTNER/PROSPECT（自助区），
     * 老手机号复用。PROSPECT 能登录但权限锁在自助区，要交易权限走供应商准入审批。
     */
    @Transactional
    public String provisionByMobile(String mobile) {
        var existing = identityRepository.findByIdpExternalId("local", mobile);
        if (existing.isPresent()) {
            Identity hit = existing.get();
            if (!hit.getStatus().canTransact() && hit.getStatus() != IdentityStatus.PROSPECT) {
                throw new BizException(403, "账号不可登录，状态：" + hit.getStatus());
            }
            return hit.id();
        }
        Identity identity = new Identity(
                "id-" + UUID.randomUUID(), IdType.PARTNER, "手机用户-" + mobile, mobile,
                null, null, IdentityStatus.PROSPECT);
        identity.addBinding(new IdpBinding(
                "b-" + UUID.randomUUID(), identity.id(), "local", mobile, null));
        identity.grant(new AccessGrant(
                "g-" + UUID.randomUUID(), identity.id(), AccessGrant.DataScope.TENANT,
                "read", "masked", "self-service", null, "JIT-sms"));
        identityRepository.save(identity);
        return identity.id();
    }

    /** 把聚合内累积的领域事件写入 outbox（事务提交后由投递器发出）。 */
    private void flushEvents(Identity identity) {
        for (DomainEvent event : identity.pullEvents()) {
            String type = event instanceof IdentityDisabledEvent ? "identity.disabled" : "identity.activated";
            outboxRepository.append(identity.id(), event,
                    "{\"type\":\"" + type + "\",\"eventId\":\"" + event.eventId()
                            + "\",\"identityId\":\"" + identity.id() + "\"}");
        }
    }
}
