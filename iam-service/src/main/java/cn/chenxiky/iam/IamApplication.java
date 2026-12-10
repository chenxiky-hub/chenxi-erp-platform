package cn.chenxiky.iam;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** IAM 身份域启动类（参考 ddd-archetype 的 Launcher 命名约定）。 */
@SpringBootApplication(scanBasePackages = "cn.chenxiky")
@EnableScheduling
public class IamApplication {
    public static void main(String[] args) {
        SpringApplication.run(IamApplication.class, args);
    }
}
