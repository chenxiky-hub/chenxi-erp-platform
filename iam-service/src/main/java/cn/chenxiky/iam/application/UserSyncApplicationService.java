package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.service.IdpDirectoryClient;
import cn.chenxiky.iam.infrastructure.idp.IdpProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 通讯录用户同步用例：飞书 / 钉钉组织架构 → 本地统一身份主数据。
 *
 * <p>幂等口径：以 (provider, unionId) 作为权威主键。
 * <ul>
 *   <li>本地无 binding → 复用 JIT 建账号（EMPLOYEE + 最小只读权限，符合"未审批不给交易权限"）；</li>
 *   <li>本地已有 → 只补齐姓名/手机号/部门等主数据字段，不动状态、不动凭证、不动已有授权；</li>
 *   <li>离职禁用账号不因同步被复活；异常单条跳过并计数，不中断整批。</li>
 * </ul>
 * 同步只做「对齐」，不做删除——保住历史单据的 identity_id 与审计链（与离职口径一致）。
 */
@Service
public class UserSyncApplicationService {

    private final Map<AuthProvider, IdpDirectoryClient> directoryClients;
    private final IdentityRepository identityRepository;
    private final IdentityApplicationService identityApp;
    private final IdpProperties props;

    public UserSyncApplicationService(
            @Qualifier("idpDirectoryClientMap") Map<AuthProvider, IdpDirectoryClient> directoryClients,
            IdentityRepository identityRepository,
            IdentityApplicationService identityApp,
            IdpProperties props) {
        this.directoryClients = directoryClients;
        this.identityRepository = identityRepository;
        this.identityApp = identityApp;
        this.props = props;
    }

    @Transactional
    public SyncResult sync(AuthProvider provider) {
        if (!provider.isExternal()) throw new BizException(400, "不支持的同步渠道");
        IdpDirectoryClient client = directoryClients.get(provider);
        if (client == null) throw new BizException(500, "同步渠道未配置：" + provider);

        List<IdpProfile> profiles;
        try {
            profiles = client.fetchAll();
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new BizException(400, e.getMessage());
        } catch (RuntimeException e) {
            throw new BizException(502, "通讯录读取失败：" + e.getMessage());
        }

        int created = 0, updated = 0, skipped = 0;
        for (IdpProfile p : profiles) {
            if (p == null || p.externalId() == null || p.externalId().isBlank()) {
                skipped++;
                continue;
            }
            try {
                var hit = identityRepository.findByIdpExternalId(provider.code(), p.externalId());
                if (hit.isEmpty()) {
                    identityApp.provisionExternal(p);   // 新建：最小权限，交易权限仍走审批
                    created++;
                } else {
                    Identity cur = hit.get();
                    if (mergeProfile(cur, p)) {
                        identityRepository.save(rebuild(cur, p));
                        updated++;
                    } else {
                        skipped++;
                    }
                }
            } catch (BizException e) {
                // 单条失败（如已禁用账号）不阻断整批，计数后继续
                skipped++;
            }
        }
        return new SyncResult(provider.code(), props.isReal() ? "real" : "mock",
                profiles.size(), created, updated, skipped);
    }

    /** 判断第三方主数据是否带来有效变更：只认非空字段，避免把本地已有值清空。 */
    private boolean mergeProfile(Identity cur, IdpProfile p) {
        return present(p.name()) && !p.name().equals(cur.getName())
                || present(p.mobile()) && !p.mobile().equals(cur.getMobile())
                || present(p.externalOrgId()) && !p.externalOrgId().equals(cur.getOrgId());
    }

    /** Identity 基础字段为 final，用重建保持聚合不变式，并完整保留 bindings/grants/status。 */
    private Identity rebuild(Identity cur, IdpProfile p) {
        Identity updated = new Identity(cur.id(), cur.getIdType(),
                present(p.name()) ? p.name() : cur.getName(),
                present(p.mobile()) ? p.mobile() : cur.getMobile(),
                present(p.externalOrgId()) ? p.externalOrgId() : cur.getOrgId(),
                cur.getDeptId(), cur.getStatus());
        cur.getBindings().forEach(updated::addBinding);
        cur.getGrants().forEach(updated::grant);
        return updated;
    }

    private static boolean present(String s) {
        return s != null && !s.isBlank();
    }

    /** 同步结果：总数 / 新建 / 更新 / 跳过（含无变更与单条失败）。 */
    public record SyncResult(String provider, String mode, int total,
                             int created, int updated, int skipped) {}
}
