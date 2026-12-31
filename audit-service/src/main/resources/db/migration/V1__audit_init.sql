-- 晨溪 ERP · 审计域（V1）。
-- 审计只读通道：跨域只读视图 + append-only 访问留痕 + 受控导出。
-- 红线：审计方跨租户可读、一律不可写；审计者自己的访问也写留痕，本人不可删改。

-- ① 访问留痕（append-only：只插入，无 UPDATE/DELETE 通道——应用层与权限双重保证）
CREATE TABLE sc_cxky_audit_log (
    log_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    identity_id   VARCHAR(64) NOT NULL,           -- 访问者身份
    identity_type VARCHAR(16) NOT NULL,           -- EMPLOYEE/AUDITOR/SYSTEM
    action        VARCHAR(32) NOT NULL,           -- READ_VIEW / READ_TIMELINE / EXPORT
    domain        VARCHAR(32) NOT NULL,           -- inventory/planning/order/fulfillment/logistics/finance
    entity_ref    VARCHAR(128),                   -- 被访问对象（scOrderNo/outboundNo/trackingNo…）
    -- 访问上下文（审计自己的行为也要可审计）
    purpose       VARCHAR(64),                    -- 用途声明（留痕强制填写）
    result_count  INT,                            -- 返回数据行数
    export_ref    VARCHAR(64),                    -- EXPORT 时关联导出单
    ip            VARCHAR(64),
    user_agent    VARCHAR(255),
    occurred_at   TIMESTAMP NOT NULL,
    CONSTRAINT uk_cxky_audit_log UNIQUE (log_id)
);
CREATE INDEX idx_cxky_audit_log_ident ON sc_cxky_audit_log(identity_id, occurred_at);
CREATE INDEX idx_cxky_audit_log_domain ON sc_cxky_audit_log(domain, entity_ref);
CREATE INDEX idx_cxky_audit_log_time ON sc_cxky_audit_log(occurred_at);

-- ② 受控导出单（脱敏 + 水印 + 审批——导出必须审批通过才可执行）
CREATE TABLE sc_cxky_export_request (
    export_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    export_no     VARCHAR(64) NOT NULL,
    requester_id  VARCHAR(64) NOT NULL,
    domain        VARCHAR(32) NOT NULL,
    entity_scope  VARCHAR(255) NOT NULL,          -- 导出范围描述（如 scOrderNo 列表）
    reason        VARCHAR(255) NOT NULL,          -- 导出事由（强制）
    -- 状态机：PENDING→APPROVED→EXECUTED / REJECTED
    status        VARCHAR(32) NOT NULL,
    approved_by   VARCHAR(64),
    approved_at   TIMESTAMP,
    executed_at   TIMESTAMP,
    row_count     INT,                            -- 实际导出行数
    watermark     VARCHAR(128),                   -- 水印标识（导出者+时间戳）
    created_at    TIMESTAMP,
    CONSTRAINT uk_cxky_export_no UNIQUE (export_no)
);
CREATE INDEX idx_cxky_export_status ON sc_cxky_export_request(status);
