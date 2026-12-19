-- 晨溪 ERP · 审批流配置化（V11）：审批链从 yml 搬到数据库，页面可配即时生效。
-- 一个业务类型一条配置（JSON 档位规则数组），改配置不改代码。

CREATE TABLE sc_cxky_approval_flow_config (
    config_id   VARCHAR(64) NOT NULL PRIMARY KEY,
    biz_type    VARCHAR(32) NOT NULL,
    biz_name    VARCHAR(64) NOT NULL,           -- 业务名（展示）：采购单/备货需求…
    ticket_prefix VARCHAR(32) NOT NULL DEFAULT 'APPR',
    tiers_json  TEXT NOT NULL,                  -- 档位规则 JSON：[{maxAmount, chain}]
    enabled     TINYINT(1) NOT NULL DEFAULT 1,
    remark      VARCHAR(255),
    updated_by  VARCHAR(64),
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP,
    CONSTRAINT uk_cxky_flow_config_biz UNIQUE (biz_type)
);

-- 种子：把 yml 里的业务路由表搬进来（页面可改）
INSERT INTO sc_cxky_approval_flow_config (config_id, biz_type, biz_name, ticket_prefix, tiers_json, enabled, remark, created_at) VALUES
('afc-po', 'PO', '采购单', 'APPR-PO',
 '[{"maxAmount":2000,"chain":[]},{"maxAmount":30000,"chain":["manager"]},{"maxAmount":999999999,"chain":["manager","director"]}]',
 1, '采购金额分档：2k 免审 / 3w 主管 / 以上双级', NOW()),
('afc-requisition', 'REQUISITION', '备货需求', 'APPR-REQ',
 '[{"maxAmount":999999999,"chain":["planner"]}]',
 1, '需求一律计划主管审', NOW()),
('afc-payment', 'PAYMENT', '付款', 'APPR-PAY',
 '[{"maxAmount":999999999,"chain":["finance","director"]}]',
 1, '付款双级：财务+总监', NOW()),
('afc-agent', 'AGENT_ACTION', 'Agent 操作', 'APPR-AGENT',
 '[{"maxAmount":999999999,"chain":["manager"]}]',
 1, 'Agent HITL 写操作人审', NOW())
ON DUPLICATE KEY UPDATE biz_name = VALUES(biz_name);
