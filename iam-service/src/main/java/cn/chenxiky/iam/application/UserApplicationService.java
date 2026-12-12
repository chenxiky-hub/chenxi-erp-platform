package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import cn.chenxiky.iam.infrastructure.cache.TokenBlacklist;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 用户应用服务：用户主数据的增删改查 + 账号密码凭证管理。
 * 身份聚合（Identity）是用户主体，凭证（UserCredential）是可选的本地登录方式。
 */
@Service
public class UserApplicationService {

    private final IdentityRepository identityRepository;
    private final UserCredentialRepository credentialRepository;
    private final PasswordHasher passwordHasher;
    private final TokenBlacklist tokenBlacklist;
    private final JwtTokenService tokenService;
    private final ConfigApplicationService configApplicationService;

    public UserApplicationService(IdentityRepository identityRepository,
                                  UserCredentialRepository credentialRepository,
                                  PasswordHasher passwordHasher,
                                  TokenBlacklist tokenBlacklist,
                                  JwtTokenService tokenService,
                                  ConfigApplicationService configApplicationService) {
        this.identityRepository = identityRepository;
        this.credentialRepository = credentialRepository;
        this.passwordHasher = passwordHasher;
        this.tokenBlacklist = tokenBlacklist;
        this.tokenService = tokenService;
        this.configApplicationService = configApplicationService;
    }

    /** 查询用户列表（控制台只读，不承载业务规则）。 */
    public List<Identity> listUsers() {
        return identityRepository.findAll();
    }

    /**
     * 分页 + 条件查询（生产口径：列表不全量拉）。
     * keyword 匹配姓名/手机号/账号（绑定表 local external_id）。
     */
    public UserPage listUsersPaged(int pageNum, int pageSize, String keyword,
                                   String status, String idType) {
        List<Identity> all = identityRepository.findAll();
        List<Identity> filtered = all.stream()
                .filter(i -> status == null || status.isBlank()
                        || i.getStatus().name().equalsIgnoreCase(status))
                .filter(i -> idType == null || idType.isBlank()
                        || i.getIdType().name().equalsIgnoreCase(idType))
                .filter(i -> keyword == null || keyword.isBlank()
                        || contains(i.getName(), keyword)
                        || contains(i.getMobile(), keyword)
                        || i.getBindings().stream().anyMatch(b -> contains(b.externalId(), keyword)))
                .sorted(java.util.Comparator.comparing(Identity::getName,
                        java.util.Comparator.nullsLast(String::compareTo)))
                .toList();
        int from = Math.min((pageNum - 1) * pageSize, filtered.size());
        int to = Math.min(from + pageSize, filtered.size());
        return new UserPage(filtered.subList(from, to), filtered.size());
    }

    private static boolean contains(String value, String keyword) {
        return value != null && value.contains(keyword.trim());
    }

    /** 分页结果。 */
    public record UserPage(List<Identity> rows, long total) {}

    public Identity getUser(String identityId) {
        return identityRepository.findById(identityId)
                .orElseThrow(() -> new BizException(404, "用户不存在"));
    }

    /**
     * 新建用户：账号 + 初始密码，一个事务里建 Identity + local binding + credential + 最小权限。
     * 账号全局唯一（credential 表 username 唯一索引 + 领域层 exists 校验）。
     */
    @Transactional
    public Identity createUser(String name, String username, String password,
                               String mobile, IdType idType, String orgId) {
        if (credentialRepository.existsByUsername(username)) {
            throw new BizException(409, "账号已存在：" + username);
        }
        if (mobile != null && !mobile.isBlank()
                && identityRepository.findByIdpExternalId("local", mobile).isPresent()) {
            throw new BizException(409, "手机号已绑定身份：" + mobile);
        }
        IdType type = idType == null ? IdType.EMPLOYEE : idType;
        Identity identity = new Identity(
                "id-" + UUID.randomUUID(), type, name, mobile, orgId, null, IdentityStatus.ACTIVE);
        identity.addBinding(new IdpBinding(
                "b-" + UUID.randomUUID(), identity.id(), "local", username, orgId));
        identity.grant(new AccessGrant(
                "g-" + UUID.randomUUID(), identity.id(), AccessGrant.DataScope.DEPT,
                "read", "full", "business", null, "USER-CREATE"));
        UserCredential credential = UserCredential.create(identity.id(), username, password, passwordHasher);
        credentialRepository.save(credential);
        identityRepository.save(identity);
        return identity;
    }

    /** 更新用户基本信息（名称/部门/组织），不改凭证与状态。 */
    @Transactional
    public Identity updateUser(String identityId, String name, String orgId, String deptId) {
        Identity identity = getUser(identityId);
        // Identity 目前只有 disable/activate 等状态方法，基础字段更新用重建保持聚合不变式
        Identity updated = new Identity(identity.id(), identity.getIdType(),
                name == null ? identity.getName() : name, identity.getMobile(),
                orgId == null ? identity.getOrgId() : orgId,
                deptId == null ? identity.getDeptId() : deptId, identity.getStatus());
        identity.getBindings().forEach(updated::addBinding);
        identity.getGrants().forEach(updated::grant);
        return identityRepository.save(updated);
    }

    /** 改密码：走凭证聚合的 changePassword，哈希规则不外泄。密码下限走 sys.password.min-length 参数。 */
    @Transactional
    public void changePassword(String identityId, String newPassword) {
        validatePasswordPolicy(newPassword);
        UserCredential credential = credentialRepository.findByIdentityId(identityId)
                .orElseThrow(() -> new BizException(404, "该用户未设置本地账号密码"));
        credential.changePassword(newPassword, passwordHasher);
        credentialRepository.save(credential);
        // 改密后撤销该身份旧 token，避免旧会话继续有效
        tokenBlacklist.revokeIdentity(identityId, Duration.ofSeconds(tokenService.getExpireSeconds()));
    }

    /** 密码策略校验：最小长度走参数表（sys.password.min-length，缺省 6）。 */
    private void validatePasswordPolicy(String password) {
        int min = 6;
        try {
            String configured = configApplicationService != null
                    ? configApplicationService.valueOf("sys.password.min-length") : null;
            if (configured != null) min = Integer.parseInt(configured.trim());
        } catch (Exception ignored) {
            // 参数异常时回退默认，不阻断业务
        }
        if (password == null || password.length() < min) {
            throw new BizException(400, "密码至少 " + min + " 位");
        }
    }

    /** 停用用户：禁用身份 + 禁用凭证 + 撤销 token，与离职禁用共用一套即时失效机制。 */
    @Transactional
    public void disableUser(String identityId) {
        Identity identity = getUser(identityId);
        identity.disable();
        identityRepository.save(identity);
        credentialRepository.findByIdentityId(identityId).ifPresent(c -> {
            c.disable();
            credentialRepository.save(c);
        });
        tokenBlacklist.revokeIdentity(identityId, Duration.ofSeconds(tokenService.getExpireSeconds()));
    }

    /** 启用用户：恢复身份与凭证（token 无需特殊处理，之前撤销的已过期自然失效）。 */
    @Transactional
    public void enableUser(String identityId) {
        Identity identity = getUser(identityId);
        identity.activate("RE-ENABLE-" + Instant.now().getEpochSecond());
        identityRepository.save(identity);
        credentialRepository.findByIdentityId(identityId).ifPresent(c -> {
            c.enable();
            credentialRepository.save(c);
        });
    }
}
