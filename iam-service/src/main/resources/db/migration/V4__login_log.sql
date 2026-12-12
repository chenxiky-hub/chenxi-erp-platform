-- 晨溪 ERP · 登录审计日志。
-- 每次登录（成功/失败）都留痕：谁、什么方式、从哪（IP/UA）、结果、token 指纹。
-- 用途：安全审计、异常登录告警、踢下线（按 jti 撤销）。

CREATE TABLE sc_cxky_login_log (
    log_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    identity_id   VARCHAR(64),               -- 失败时可能无身份（如账号不存在）
    login_name    VARCHAR(128),              -- 尝试登录的账号/手机号
    login_type    VARCHAR(32) NOT NULL,      -- PASSWORD / SMS / FEISHU / DINGTALK
    success       BOOLEAN NOT NULL,
    fail_reason   VARCHAR(255),              -- 失败原因（密码错误/验证码过期/state 校验失败等）
    ip            VARCHAR(64),
    user_agent    VARCHAR(512),
    token_jti     VARCHAR(64),               -- 成功登录的 token 指纹（可按 jti 踢下线）
    login_at      TIMESTAMP NOT NULL,
    CONSTRAINT idx_cxky_login_log_identity FOREIGN KEY (identity_id) REFERENCES sc_cxky_identity (identity_id) ON DELETE SET NULL
);
CREATE INDEX idx_cxky_login_log_time ON sc_cxky_login_log(login_at);
CREATE INDEX idx_cxky_login_log_identity ON sc_cxky_login_log(identity_id);
CREATE INDEX idx_cxky_login_log_type ON sc_cxky_login_log(login_type);
