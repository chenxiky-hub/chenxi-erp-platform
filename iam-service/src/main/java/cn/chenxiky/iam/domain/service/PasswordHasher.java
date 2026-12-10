package cn.chenxiky.iam.domain.service;

/**
 * 密码哈希端口（领域服务接口）：领域层定义能力，基础设施层用 BCrypt 实现。
 * 换算法不改领域代码——依赖倒置。
 */
public interface PasswordHasher {
    String hash(String rawPassword);
    boolean matches(String rawPassword, String hashedPassword);
}
