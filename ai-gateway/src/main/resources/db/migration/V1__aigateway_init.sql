-- 晨溪 ERP · AI 能力层（V1）。
-- MCP 工具网关：工具注册表 + 调用审计（append-only）+ HITL 审批关联。

-- ① 工具调用留痕（append-only：Agent 每次工具调用都记录——可观测与成本依据）
CREATE TABLE sc_cxky_tool_call (
    call_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    tool_name     VARCHAR(64) NOT NULL,
    caller        VARCHAR(128) NOT NULL,           -- 调用方（agent 名称/会话）
    arguments     TEXT,                             -- 入参 JSON
    -- 只读工具直接执行；写工具走 HITL：PENDING(审批中) EXECUTED(审批通过已执行) REJECTED
    call_status   VARCHAR(16) NOT NULL,
    result        TEXT,                             -- 出参 JSON
    error_message VARCHAR(512),
    approval_ticket_id VARCHAR(64),                 -- 写操作关联的审批单
    cost          DECIMAL(18,4),                    -- 本次调用成本（计量）
    latency_ms    INT,                              -- 耗时
    occurred_at   TIMESTAMP NOT NULL,
    CONSTRAINT uk_cxky_tool_call UNIQUE (call_id)
);
CREATE INDEX idx_cxky_tool_call_tool ON sc_cxky_tool_call(tool_name, occurred_at);
CREATE INDEX idx_cxky_tool_call_status ON sc_cxky_tool_call(call_status);
