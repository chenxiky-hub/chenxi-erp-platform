-- 晨溪 ERP · 采购域电商化升级（V7）：
-- ① 备货需求（Requisition）源头单据 + 按供应商拆单转 PO
-- ② PO 承诺交期（电商断货=断销售，催交底座）
-- ③ 行项质检不良数量（来料质检拆良品/不良品）

CREATE TABLE sc_cxky_requisition (
    requisition_id VARCHAR(64) NOT NULL PRIMARY KEY,
    req_no         VARCHAR(64) NOT NULL,
    source         VARCHAR(16)  NOT NULL DEFAULT 'MANUAL',
    status         VARCHAR(32) NOT NULL,
    created_by     VARCHAR(64),
    remark         VARCHAR(255),
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT uk_cxky_req_no UNIQUE (req_no)
);
CREATE INDEX idx_cxky_req_status ON sc_cxky_requisition(status);

CREATE TABLE sc_cxky_req_line (
    line_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    requisition_id VARCHAR(64) NOT NULL,
    sku            VARCHAR(64) NOT NULL,
    qty            DECIMAL(12,2) NOT NULL,
    supplier_id    VARCHAR(64) NOT NULL,
    converted_qty  DECIMAL(12,2) NOT NULL DEFAULT 0,
    remark         VARCHAR(255),
    CONSTRAINT fk_cxky_req_line_req FOREIGN KEY (requisition_id)
        REFERENCES sc_cxky_requisition (requisition_id) ON DELETE CASCADE
);
CREATE INDEX idx_cxky_req_line_req ON sc_cxky_req_line(requisition_id);

-- PO 头补交期
ALTER TABLE sc_cxky_po ADD COLUMN promised_date DATE NULL AFTER seal_file_url;

-- PO 行补质检不良
ALTER TABLE sc_cxky_po_line ADD COLUMN rejected_qty DECIMAL(12,2) NOT NULL DEFAULT 0 AFTER received_qty;

-- 需求域事件并入采购域 outbox（同表复用）
