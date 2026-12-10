package cn.chenxiky.iam.infrastructure.cache;

import java.time.Duration;

/**
 * Token 撤销名单（离职即时失效的核心）。
 * 自包含 JWT 无法主动作废，靠 jti / identityId 黑名单在验签时拦截。
 * 生产用 Redis 实现，开发用内存实现，领域层不感知。
 */
public interface TokenBlacklist {

    /** 撤销某个 jti（单条 token），duration 后自动过期（与 token 剩余有效期对齐）。 */
    void revokeJti(String jti, Duration ttl);

    /** 按身份撤销：记录该身份的失效时间点，之后签发的 token 早于此时间的一律拒绝。 */
    void revokeIdentity(String identityId, Duration ttl);

    boolean isJtiRevoked(String jti);

    /** 该身份是否在指定时间之后被撤销（token 的 iat 早于撤销时间则失效）。 */
    boolean isIdentityRevokedAfter(String identityId, long tokenIssuedAtEpochSec);
}
