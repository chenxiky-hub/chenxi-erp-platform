-- 晨溪 ERP · 审批域（V10）。
-- ApprovalTicket：bizType+bizId 路由业务单据，多级审批链节点留痕。

CREATE TABLE sc_cxky_approval_ticket (
    ticket_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    biz_type      VARCHAR(32) NOT NULL,           -- PO / REQUISITION / PAYMENT / AGENT_ACTION
    biz_id        VARCHAR(64) NOT NULL,
    biz_no        VARCHAR(64),
    amount        DECIMAL(14,2),
    currency      VARCHAR(8) DEFAULT 'CNY',
    submitter_id  VARCHAR(64),
    summary       VARCHAR(255),
    node_index    INT NOT NULL DEFAULT 0,
    status        VARCHAR(16) NOT NULL,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT idx_cxky_ticket_biz UNIQUE (biz_type, biz_id, status)
);
CREATE INDEX idx_cxky_ticket_status ON sc_cxky_approval_ticket(status, biz_type);

-- 审批链节点（每节点角色路由 + 处理留痕）
CREATE TABLE sc_cxky_approval_node (
    node_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    ticket_id     VARCHAR(64) NOT NULL,
    seq           INT NOT NULL,
    required_role VARCHAR(32) NOT NULL,
    approver_id   VARCHAR(64),
    action        VARCHAR(16),                    -- APPROVE / REJECT
    comment       VARCHAR(512),
    acted_at      TIMESTAMP,
    CONSTRAINT fk_cxky_node_ticket FOREIGN KEY (ticket_id)
        REFERENCES sc_cxky_approval_ticket (ticket_id) ON DELETE CASCADE
);
CREATE INDEX idx_cxky_node_ticket ON sc_cxky_approval_node(ticket_id);

-- 审批域 outbox（approved / rejected 事件 → 业务域消费推进状态机）
CREATE TABLE sc_cxky_approval_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT,
    occurred_at  TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);
