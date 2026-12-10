package cn.chenxiky.iam.infrastructure.cache;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.service.OAuthStateStore;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

/**
 * prod 的 OAuth2 state 存储：Redis 原生 TTL + delete 原子消费（防多实例并发重放）。
 * key 带 provider 前缀，state 只存占位值，不存任何敏感信息。
 */
@Component
@Profile("prod")
public class RedisOAuthStateStore implements OAuthStateStore {

    private static final String PREFIX = "idp:oauth:state:";
    private static final Duration TTL = Duration.ofSeconds(300);
    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    public RedisOAuthStateStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public String issue(AuthProvider provider) {
        byte[] buf = new byte[24];
        random.nextBytes(buf);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
        redis.opsForValue().set(key(provider, state), "1", TTL);
        return state;
    }

    @Override
    public boolean consume(AuthProvider provider, String state) {
        if (state == null || state.isBlank()) return false;
        // delete 返回 true 表示本次是第一个消费者，天然防重放
        return Boolean.TRUE.equals(redis.delete(key(provider, state)));
    }

    private static String key(AuthProvider provider, String state) {
        return PREFIX + provider.code() + ":" + state;
    }
}
