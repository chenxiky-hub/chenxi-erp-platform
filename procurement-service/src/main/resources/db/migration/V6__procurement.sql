-- 晨溪 ERP · 采购域初始 schema（V6，采购域独立序列避免与 iam 混淆）。
-- 表前缀 sc_cxky_po_ 做域隔离（同库不同域）。
-- 兼容 H2(MODE=MySQL) 与 MySQL 8。

CREATE TABLE sc_cxky_po (
    po_id         VARCHAR(64) NOT NULL PRIMARY KEY,
    po_no         VARCHAR(64) NOT NULL,
    supplier_id   VARCHAR(64) NOT NULL,
    currency      VARCHAR(8)  NOT NULL DEFAULT 'CNY',
    status        VARCHAR(32) NOT NULL,
    created_by    VARCHAR(64),
    approval_id   VARCHAR(64),
    seal_file_url VARCHAR(255),
    remark        VARCHAR(255),
    total_amount  DECIMAL(14,2),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_po_no UNIQUE (po_no)
);
CREATE INDEX idx_cxky_po_supplier ON sc_cxky_po(supplier_id);
CREATE INDEX idx_cxky_po_status ON sc_cxky_po(status);

CREATE TABLE sc_cxky_po_line (
    line_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    po_id        VARCHAR(64) NOT NULL,
    sku          VARCHAR(64) NOT NULL,
    qty          DECIMAL(12,2) NOT NULL,
    unit_price   DECIMAL(12,4) NOT NULL,
    received_qty DECIMAL(12,2) NOT NULL DEFAULT 0,
    remark       VARCHAR(255),
    CONSTRAINT fk_cxky_po_line_po FOREIGN KEY (po_id) REFERENCES sc_cxky_po (po_id) ON DELETE CASCADE
);
CREATE INDEX idx_cxky_po_line_po ON sc_cxky_po_line(po_id);

-- 采购域 outbox（与 iam 同模式，域内独立）
CREATE TABLE sc_cxky_po_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT,
    occurred_at  TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);
CREATE INDEX idx_cxky_po_outbox_pending ON sc_cxky_po_outbox(published_at, occurred_at);
