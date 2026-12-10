package cn.chenxiky.iam.infrastructure.idp;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 第三方 IdP 配置：模式开关 + 应用凭证 + 通讯录同步参数。
 *
 * <p>{@code idp.mode} 是全局开关：
 * <ul>
 *   <li>mock：无需企业凭证，授权码即模拟 unionId，本地即可跑通全链路（默认）；</li>
 *   <li>real：走真实 OAuth2 授权页 + 通讯录 API，需要配置 app 凭证与公网回调地址。</li>
 * </ul>
 * 与 Spring profile 解耦：dev 也能切 real 做联调，不必强绑 prod 的 MySQL/Redis。
 * 所有敏感值走环境变量，禁止写死在配置文件里。
 */
@ConfigurationProperties("idp")
public class IdpProperties {

    /** mock | real */
    private String mode = "mock";
    private Feishu feishu = new Feishu();
    private Dingtalk dingtalk = new Dingtalk();
    private Sync sync = new Sync();

    public boolean isReal() {
        return "real".equalsIgnoreCase(mode);
    }

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public Feishu getFeishu() { return feishu; }
    public void setFeishu(Feishu feishu) { this.feishu = feishu; }
    public Dingtalk getDingtalk() { return dingtalk; }
    public void setDingtalk(Dingtalk dingtalk) { this.dingtalk = dingtalk; }
    public Sync getSync() { return sync; }
    public void setSync(Sync sync) { this.sync = sync; }

    /** 飞书自建应用凭证（开放平台 → 凭据与基础信息）。 */
    public static class Feishu {
        private String appId;
        private String appSecret;
        private String redirectUri;

        public String getAppId() { return appId; }
        public void setAppId(String appId) { this.appId = appId; }
        public String getAppSecret() { return appSecret; }
        public void setAppSecret(String appSecret) { this.appSecret = appSecret; }
        public String getRedirectUri() { return redirectUri; }
        public void setRedirectUri(String redirectUri) { this.redirectUri = redirectUri; }
    }

    /** 钉钉应用凭证（AppKey 即 Client ID）。 */
    public static class Dingtalk {
        private String appKey;
        private String appSecret;
        private String redirectUri;

        public String getAppKey() { return appKey; }
        public void setAppKey(String appKey) { this.appKey = appKey; }
        public String getAppSecret() { return appSecret; }
        public void setAppSecret(String appSecret) { this.appSecret = appSecret; }
        public String getRedirectUri() { return redirectUri; }
        public void setRedirectUri(String redirectUri) { this.redirectUri = redirectUri; }
    }

    /** 通讯录同步：手动端点始终可用，定时任务默认关闭。 */
    public static class Sync {
        private boolean enabled = false;
        private long fixedDelayMs = 3600000L;
        /** 飞书根部门：0 表示从根递归；钉钉根部门通常为 1。 */
        private String feishuDepartmentId = "0";
        private String dingtalkDeptId = "1";
        /** 单次同步最大拉取人数，防御性上限。 */
        private int maxUsers = 2000;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public long getFixedDelayMs() { return fixedDelayMs; }
        public void setFixedDelayMs(long fixedDelayMs) { this.fixedDelayMs = fixedDelayMs; }
        public String getFeishuDepartmentId() { return feishuDepartmentId; }
        public void setFeishuDepartmentId(String feishuDepartmentId) { this.feishuDepartmentId = feishuDepartmentId; }
        public String getDingtalkDeptId() { return dingtalkDeptId; }
        public void setDingtalkDeptId(String dingtalkDeptId) { this.dingtalkDeptId = dingtalkDeptId; }
        public int getMaxUsers() { return maxUsers; }
        public void setMaxUsers(int maxUsers) { this.maxUsers = maxUsers; }
    }
}
