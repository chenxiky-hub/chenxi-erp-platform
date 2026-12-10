package cn.chenxiky.iam.domain.model;

import cn.chenxiky.iam.domain.service.PasswordHasher;

import java.time.Instant;

/**
 * 账号密码凭证：账号（用户名）与身份的绑定，持有密码哈希。
 * 一个 Identity 可以没有密码（纯第三方登录），也可以有一个本地账号凭证。
 * 密码校验委托给 PasswordHasher 端口，领域层不依赖具体算法（BCrypt 等）。
 */
public class UserCredential {

    private final String identityId;
    private final String username;
    private String passwordHash;
    private boolean enabled;
    private Instant updatedAt;

    public UserCredential(String identityId, String username, String passwordHash, boolean enabled, Instant updatedAt) {
        this.identityId = identityId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.updatedAt = updatedAt;
    }

    /** 工厂：用端口加密明文密码后创建凭证。 */
    public static UserCredential create(String identityId, String username, String rawPassword, PasswordHasher hasher) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("账号不能为空");
        if (rawPassword == null || rawPassword.length() < 6) throw new IllegalArgumentException("密码至少 6 位");
        return new UserCredential(identityId, username, hasher.hash(rawPassword), true, Instant.now());
    }

    /** 校验密码：禁用账号直接失败，避免"密码对但账号停用"被当成正常登录。 */
    public boolean verify(String rawPassword, PasswordHasher hasher) {
        if (!enabled) return false;
        if (rawPassword == null) return false;
        return hasher.matches(rawPassword, passwordHash);
    }

    public void changePassword(String rawPassword, PasswordHasher hasher) {
        if (rawPassword == null || rawPassword.length() < 6) throw new IllegalArgumentException("密码至少 6 位");
        this.passwordHash = hasher.hash(rawPassword);
        this.updatedAt = Instant.now();
    }

    public void disable() {
        this.enabled = false;
        this.updatedAt = Instant.now();
    }

    public void enable() {
        this.enabled = true;
        this.updatedAt = Instant.now();
    }

    public String identityId() { return identityId; }
    public String username() { return username; }
    public String passwordHash() { return passwordHash; }
    public boolean isEnabled() { return enabled; }
    public Instant updatedAt() { return updatedAt; }
}
