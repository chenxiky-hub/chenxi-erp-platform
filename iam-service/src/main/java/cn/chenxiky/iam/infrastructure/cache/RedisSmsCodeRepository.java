package cn.chenxiky.iam.infrastructure.cache;

import cn.chenxiky.iam.domain.model.SmsCode;
import cn.chenxiky.iam.domain.repository.SmsCodeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * prod 验证码仓储：Redis 原生 TTL 到期自动删除。
 * 值用 JSON 存储（attempts/used 随校验推进写回）。
 */
@Component
@Profile("prod")
public class RedisSmsCodeRepository implements SmsCodeRepository {

    private static final String PREFIX = "sms:login:";

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public RedisSmsCodeRepository(StringRedisTemplate redis, ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper;
    }

    @Override
    public void save(String mobile, SmsCode code) {
        try {
            Data data = new Data(code.code(), code.issuedAt().getEpochSecond(),
                    code.expiresAt().getEpochSecond(), code.attempts(), code.isUsed());
            Duration ttl = Duration.between(Instant.now(), code.expiresAt());
            if (ttl.isNegative() || ttl.isZero()) return;
            redis.opsForValue().set(PREFIX + mobile, mapper.writeValueAsString(data), ttl);
        } catch (Exception e) {
            throw new IllegalStateException("验证码写入 Redis 失败", e);
        }
    }

    @Override
    public Optional<SmsCode> find(String mobile) {
        String raw = redis.opsForValue().get(PREFIX + mobile);
        if (raw == null) return Optional.empty();
        try {
            Data d = mapper.readValue(raw, Data.class);
            SmsCode code = new SmsCode(mobile, d.code(),
                    Instant.ofEpochSecond(d.issuedAt()), Instant.ofEpochSecond(d.expiresAt()),
                    d.attempts(), d.used());
            return Optional.of(code);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void remove(String mobile) {
        redis.delete(PREFIX + mobile);
    }

    /** 序列化载体：SmsCode 的扁平快照。 */
    public record Data(String code, long issuedAt, long expiresAt, int attempts, boolean used) {}
}
