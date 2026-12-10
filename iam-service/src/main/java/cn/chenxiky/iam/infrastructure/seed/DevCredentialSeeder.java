package cn.chenxiky.iam.infrastructure.seed;

import cn.chenxiky.iam.domain.model.UserCredential;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * dev 演示账号密码凭证初始化：data.sql 只建身份，密码哈希在这里用 BCrypt 动态生成，
 * 避免把固定 hash 硬编码进 SQL（每次 hash 不同是可接受且更安全的）。
 * 演示账号：13800000000 / 123456（员工）。
 */
@Component
@Profile("dev")
public class DevCredentialSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevCredentialSeeder.class);

    private final UserCredentialRepository repository;
    private final PasswordHasher hasher;

    public DevCredentialSeeder(UserCredentialRepository repository, PasswordHasher hasher) {
        this.repository = repository;
        this.hasher = hasher;
    }

    @Override
    public void run(ApplicationArguments args) {
        String identityId = "id-demo-employee";
        if (repository.findByIdentityId(identityId).isEmpty()) {
            UserCredential credential = new UserCredential(identityId, "13800000000",
                    hasher.hash("123456"), true, java.time.Instant.now());
            repository.save(credential);
            log.info("[DEV SEED] 演示账号已创建：账号=13800000000 密码=123456（仅 dev）");
        }
    }
}
