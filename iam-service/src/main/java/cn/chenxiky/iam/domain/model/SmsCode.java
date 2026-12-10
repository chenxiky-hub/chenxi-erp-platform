package cn.chenxiky.iam.domain.model;

import java.time.Instant;

/**
 * 短信验证码值对象：集中校验规则（有效期、尝试次数、是否使用）。
 * 状态变更（标记已用、消耗尝试）由应用服务在校验通过后驱动。
 */
public class SmsCode {

    public static final int MAX_ATTEMPTS = 5;

    private final String mobile;
    private final String code;
    private final Instant expiresAt;
    private final Instant issuedAt;
    private int attempts;
    private boolean used;

    public SmsCode(String mobile, String code, Instant issuedAt, Instant expiresAt) {
        this(mobile, code, issuedAt, expiresAt, 0, false);
    }

    /** 完整构造：用于持久化回放（Redis 恢复 attempts/used 状态）。 */
    public SmsCode(String mobile, String code, Instant issuedAt, Instant expiresAt, int attempts, boolean used) {
        this.mobile = mobile;
        this.code = code;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
        this.attempts = attempts;
        this.used = used;
    }

    /** 校验输入验证码，返回是否通过；同时累计尝试次数。 */
    public boolean verify(String input, Instant now) {
        if (used) return false;
        if (now.isAfter(expiresAt)) return false;
        if (attempts >= MAX_ATTEMPTS) return false;
        attempts++;
        return code.equals(input);
    }

    public void markUsed() { this.used = true; }
    public boolean isUsed() { return used; }
    public int attempts() { return attempts; }
    public String mobile() { return mobile; }
    public String code() { return code; }
    public Instant expiresAt() { return expiresAt; }
    public Instant issuedAt() { return issuedAt; }
}
