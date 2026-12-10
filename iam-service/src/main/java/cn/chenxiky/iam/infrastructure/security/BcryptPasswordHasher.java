package cn.chenxiky.iam.infrastructure.security;

import cn.chenxiky.iam.domain.service.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** BCrypt 密码哈希实现：加盐、自适应成本，领域层无感。 */
@Component
public class BcryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, String hashedPassword) {
        if (hashedPassword == null || rawPassword == null) return false;
        try {
            return encoder.matches(rawPassword, hashedPassword);
        } catch (IllegalArgumentException e) {
            // 脏哈希数据不抛 500，按密码错误处理
            return false;
        }
    }
}
