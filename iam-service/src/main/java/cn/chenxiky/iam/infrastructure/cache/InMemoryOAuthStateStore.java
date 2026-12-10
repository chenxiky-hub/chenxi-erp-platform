package cn.chenxiky.iam.infrastructure.cache;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.service.OAuthStateStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * dev / 单机模式的 OAuth2 state 存储：内存 Map + TTL + 一次性消费。
 * 与 Redis 实现共同实现 {@link OAuthStateStore} 端口，应用层无感。
 */
@Component
@Profile("!prod")
public class InMemoryOAuthStateStore implements OAuthStateStore {

    private static final long TTL_SECONDS = 300;
    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    @Override
    public String issue(AuthProvider provider) {
        byte[] buf = new byte[24];
        random.nextBytes(buf);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
        store.put(key(provider, state), new Entry(provider, Instant.now().plusSeconds(TTL_SECONDS)));
        // 顺手清理过期项，避免长期运行内存膨胀
        Instant now = Instant.now();
        store.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
        return state;
    }

    @Override
    public boolean consume(AuthProvider provider, String state) {
        if (state == null || state.isBlank()) return false;
        Entry entry = store.remove(key(provider, state));
        return entry != null && entry.provider() == provider && entry.expiresAt().isAfter(Instant.now());
    }

    private static String key(AuthProvider provider, String state) {
        return provider.code() + ":" + state;
    }

    private record Entry(AuthProvider provider, Instant expiresAt) {}
}
