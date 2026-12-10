package cn.chenxiky.iam.infrastructure.cache;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存实现（dev profile）：无 Redis 也能跑通离职即时失效的完整链路。
 * 关键点：撤销时间用 epoch 秒存储，与 JWT 的 iat 单位一致。
 */
@Component
@Profile("dev")
public class InMemoryTokenBlacklist implements TokenBlacklist {

    private final Map<String, Instant> jtiRevokedAt = new ConcurrentHashMap<>();
    private final Map<String, Long> identityRevokedAfter = new ConcurrentHashMap<>();

    @Override
    public void revokeJti(String jti, Duration ttl) {
        jtiRevokedAt.put(jti, Instant.now().plus(ttl));
    }

    @Override
    public void revokeIdentity(String identityId, Duration ttl) {
        // 存"撤销时刻"的 epoch 秒；i at 早于该时刻的 token 全部失效
        identityRevokedAfter.put(identityId, Instant.now().getEpochSecond());
    }

    @Override
    public boolean isJtiRevoked(String jti) {
        Instant expire = jtiRevokedAt.get(jti);
        if (expire == null) return false;
        if (expire.isBefore(Instant.now())) {
            jtiRevokedAt.remove(jti);
            return false;
        }
        return true;
    }

    @Override
    public boolean isIdentityRevokedAfter(String identityId, long tokenIssuedAtEpochSec) {
        Long revokedAt = identityRevokedAfter.get(identityId);
        return revokedAt != null && tokenIssuedAtEpochSec < revokedAt;
    }
}
