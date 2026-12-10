package cn.chenxiky.iam.infrastructure.cache;

import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Redis 实现（prod profile）：token 撤销名单跨实例共享。
 * key 设计：
 *   bl:jti:{jti}        -> "1"，TTL = token 剩余有效期
 *   bl:identity:{id}    -> 撤销时刻 epoch 秒，TTL 覆盖最长 token 有效期
 */
@Component
@Profile("prod")
public class RedisTokenBlacklist implements TokenBlacklist {

    private static final String JTI_PREFIX = "bl:jti:";
    private static final String IDENTITY_PREFIX = "bl:identity:";

    private final StringRedisTemplate redis;

    public RedisTokenBlacklist(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void revokeJti(String jti, Duration ttl) {
        redis.opsForValue().set(JTI_PREFIX + jti, "1", ttl);
    }

    @Override
    public void revokeIdentity(String identityId, Duration ttl) {
        redis.opsForValue().set(IDENTITY_PREFIX + identityId,
                String.valueOf(Instant.now().getEpochSecond()), ttl);
    }

    @Override
    public boolean isJtiRevoked(String jti) {
        return Boolean.TRUE.equals(redis.hasKey(JTI_PREFIX + jti));
    }

    @Override
    public boolean isIdentityRevokedAfter(String identityId, long tokenIssuedAtEpochSec) {
        String val = redis.opsForValue().get(IDENTITY_PREFIX + identityId);
        if (val == null) return false;
        try {
            return tokenIssuedAtEpochSec < Long.parseLong(val);
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
