package cn.chenxiky.iam.domain.model;

/**
 * 登录渠道：账号密码 / 短信验证码 / 飞书 / 钉钉。
 * 与 idp_binding.idp_type 字符串一一对应，避免各层散落魔法值。
 */
public enum AuthProvider {
    LOCAL("local"),
    SMS("sms"),
    FEISHU("feishu"),
    DINGTALK("dingtalk");

    private final String code;

    AuthProvider(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static AuthProvider fromCode(String code) {
        for (AuthProvider p : values()) {
            if (p.code.equalsIgnoreCase(code)) return p;
        }
        throw new IllegalArgumentException("未知登录渠道：" + code);
    }

    /** 第三方渠道才需要 union_id 归一；本地账号用手机号/用户名。 */
    public boolean isExternal() {
        return this == FEISHU || this == DINGTALK;
    }
}
