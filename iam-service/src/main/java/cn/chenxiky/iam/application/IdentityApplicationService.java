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
