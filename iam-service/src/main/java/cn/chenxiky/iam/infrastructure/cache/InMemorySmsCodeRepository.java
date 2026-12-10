package cn.chenxiky.iam.infrastructure.cache;

import cn.chenxiky.iam.domain.model.SmsCode;
import cn.chenxiky.iam.domain.repository.SmsCodeRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * dev 验证码仓储：内存 Map + 惰性过期清理。
 * 生产用 Redis 实现（带原生 TTL），领域层无感。
 */
@Component
@Profile("dev")
public class InMemorySmsCodeRepository implements SmsCodeRepository {

    private final Map<String, SmsCode> store = new ConcurrentHashMap<>();

    @Override
    public void save(String mobile, SmsCode code) {
        store.put(mobile, code);
    }

    @Override
    public Optional<SmsCode> find(String mobile) {
        SmsCode code = store.get(mobile);
        if (code == null) return Optional.empty();
        // 惰性清理过期验证码（生产 Redis 靠 TTL 自动删）
        if (Instant.now().isAfter(code.expiresAt())) {
            store.remove(mobile);
            return Optional.empty();
        }
        return Optional.of(code);
    }

    @Override
    public void remove(String mobile) {
        store.remove(mobile);
    }
}
