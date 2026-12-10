-- 晨溪 ERP · IAM 域初始 schema
-- 同时兼容 H2(MODE=MySQL) 与 MySQL 8。表名前缀 sc_cxky_ 全局统一。

CREATE TABLE sc_cxky_identity (
    identity_id VARCHAR(64) NOT NULL PRIMARY KEY,
    id_type      VARCHAR(32) NOT NULL,
    name         VARCHAR(128) NOT NULL,
    mobile       VARCHAR(32),
    org_id       VARCHAR(64),
    dept_id      VARCHAR(64),
    status       VARCHAR(32) NOT NULL
);

CREATE TABLE sc_cxky_idp_binding (
    binding_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    identity_id     VARCHAR(64) NOT NULL,
    idp_type        VARCHAR(32) NOT NULL,
    external_id     VARCHAR(128) NOT NULL,
    external_org_id VARCHAR(128),
    CONSTRAINT uk_cxky_idp_external UNIQUE (idp_type, external_id)
);

CREATE TABLE sc_cxky_access_grant (
    grant_id    VARCHAR(64) NOT NULL PRIMARY KEY,
    identity_id VARCHAR(64) NOT NULL,
    data_scope  VARCHAR(32) NOT NULL,
    operations  VARCHAR(255) NOT NULL,
    field_policy VARCHAR(64),
    purpose     VARCHAR(64),
    expire_at   TIMESTAMP,
    source      VARCHAR(128)
);

CREATE TABLE sc_cxky_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT,
    occurred_at  TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);

CREATE INDEX idx_cxky_binding_identity ON sc_cxky_idp_binding(identity_id);
CREATE INDEX idx_cxky_grant_identity ON sc_cxky_access_grant(identity_id);
CREATE INDEX idx_cxky_outbox_pending ON sc_cxky_outbox(published_at, occurred_at);
