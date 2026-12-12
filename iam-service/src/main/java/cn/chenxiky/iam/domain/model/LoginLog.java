package cn.chenxiky.iam.domain.model;

import java.time.Instant;

/**
 * 登录日志（审计实体，非聚合根——只增不改不删）。
 * 每次登录尝试（无论成败）都记录：谁、什么方式、从哪、结果如何。
 * tokenJti 记录成功登录的 token 指纹，供「踢下线」用（按 jti 撤销）。
 */
public class LoginLog {

    private final String logId;
    private final String identityId;   // 失败尝试可能无身份（账号不存在）
    private final String loginName;    // 尝试的账号/手机号/unionId
    private final LoginType loginType;
    private final boolean success;
    private final String failReason;
    private final String ip;
    private final String userAgent;
    private final String tokenJti;
    private final Instant loginAt;

    public LoginLog(String logId, String identityId, String loginName, LoginType loginType,
                    boolean success, String failReason, String ip, String userAgent,
                    String tokenJti, Instant loginAt) {
        this.logId = logId;
        this.identityId = identityId;
        this.loginName = loginName;
        this.loginType = loginType;
        this.success = success;
        this.failReason = failReason;
        this.ip = ip;
        this.userAgent = userAgent;
        this.tokenJti = tokenJti;
        this.loginAt = loginAt;
    }

    /** 成功登录。 */
    public static LoginLog success(String identityId, String loginName, LoginType type,
                                   String ip, String userAgent, String tokenJti) {
        return new LoginLog("log-" + java.util.UUID.randomUUID(), identityId, loginName, type,
                true, null, ip, userAgent, tokenJti, Instant.now());
    }

    /** 失败登录：有身份（密码错）或无身份（账号不存在）都要记。 */
    public static LoginLog failure(String identityId, String loginName, LoginType type,
                                   String reason, String ip, String userAgent) {
        return new LoginLog("log-" + java.util.UUID.randomUUID(), identityId, loginName, type,
                false, reason, ip, userAgent, null, Instant.now());
    }

    public String getLogId() { return logId; }
    public String getIdentityId() { return identityId; }
    public String getLoginName() { return loginName; }
    public LoginType getLoginType() { return loginType; }
    public boolean isSuccess() { return success; }
    public String getFailReason() { return failReason; }
    public String getIp() { return ip; }
    public String getUserAgent() { return userAgent; }
    public String getTokenJti() { return tokenJti; }
    public Instant getLoginAt() { return loginAt; }

    /** 登录方式。 */
    public enum LoginType { PASSWORD, SMS, FEISHU, DINGTALK }
}
