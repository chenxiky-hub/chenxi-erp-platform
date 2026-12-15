-- 晨溪 ERP · 采购链路对齐上家真实流程（V8）：
-- 备货需求 →【审批】→ 请购单 PR →【跟单确认：补价/核供应商】→ 下推 PR → PO
-- 新增 PR 单据；需求状态机扩审批环节。

CREATE TABLE sc_cxky_pr (
    pr_id          VARCHAR(64) NOT NULL PRIMARY KEY,
    pr_no          VARCHAR(64) NOT NULL,
    requisition_id VARCHAR(64),              -- 来源需求（可空：支持手工 PR）
    status         VARCHAR(32) NOT NULL,
    created_by     VARCHAR(64),
    remark         VARCHAR(255),
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT uk_cxky_pr_no UNIQUE (pr_no)
);
CREATE INDEX idx_cxky_pr_status ON sc_cxky_pr(status);
CREATE INDEX idx_cxky_pr_req ON sc_cxky_pr(requisition_id);

CREATE TABLE sc_cxky_pr_line (
    line_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    pr_id         VARCHAR(64) NOT NULL,
    sku           VARCHAR(64) NOT NULL,
    qty           DECIMAL(12,2) NOT NULL,
    supplier_id   VARCHAR(64) NOT NULL,
    unit_price    DECIMAL(12,4) NOT NULL DEFAULT 0,
    converted_qty DECIMAL(12,2) NOT NULL DEFAULT 0,
    remark        VARCHAR(255),
    CONSTRAINT fk_cxky_pr_line_pr FOREIGN KEY (pr_id) REFERENCES sc_cxky_pr (pr_id) ON DELETE CASCADE
);
CREATE INDEX idx_cxky_pr_line_pr ON sc_cxky_pr_line(pr_id);

-- 需求状态机扩审批（存量数据兼容：CONFIRMED → APPROVED）
UPDATE sc_cxky_requisition SET status = 'APPROVED' WHERE status = 'CONFIRMED';
