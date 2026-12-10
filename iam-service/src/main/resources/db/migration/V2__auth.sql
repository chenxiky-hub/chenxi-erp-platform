-- 晨溪 ERP · 认证扩展：账号密码凭证表。
-- 短信验证码是一次性短时效数据，走 Redis(dev 内存)，不进关系库。
-- 兼容 H2(MODE=MySQL) 与 MySQL 8。

CREATE TABLE sc_cxky_user_credential (
    identity_id   VARCHAR(64) NOT NULL PRIMARY KEY,
    username      VARCHAR(64) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_credential_username UNIQUE (username)
);

CREATE INDEX idx_cxky_credential_username ON sc_cxky_user_credential(username);
