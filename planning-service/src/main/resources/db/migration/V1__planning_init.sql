-- 晨溪 ERP · 计划域（V1）。
-- 计划域：决定"该备多少货、什么时候下单"。
-- 业务对象：备货需求单、预测模型参数（7/14/30/60/90 加权销量 × 8 个月系数）、OTB 预算。

-- ① 备货需求单（Requisition → 采购域消费）
CREATE TABLE sc_cxky_replenish_req (
    req_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    req_no        VARCHAR(64) NOT NULL,
    sku_code      VARCHAR(64) NOT NULL,
    warehouse_id  VARCHAR(64) NOT NULL,
    -- 预测依据（快照，算法解释可回溯）
    forecast_qty  INT NOT NULL,                -- 预测需求量（加权销量）
    z_factor      DECIMAL(6,3) NOT NULL,       -- z 值（安全系数）
    suggested_qty INT NOT NULL,                -- z 值补货建议量
    current_available INT NOT NULL DEFAULT 0,  -- 计算时可用水位（库存域快照）
    reorder_point INT NOT NULL DEFAULT 0,
    -- OTB 卡控
    otb_budget    DECIMAL(18,2),               -- OTB 预算（本单消耗）
    unit_cost     DECIMAL(18,2),               -- 单位成本（预算=建议量×成本）
    otb_passed    BOOLEAN NOT NULL DEFAULT FALSE,
    -- 状态机：DRAFT→SUBMITTED→APPROVED/REJECTED→CONVERTED（采购域下推 PO 后回写）
    status        VARCHAR(32) NOT NULL,
    total_qty     INT NOT NULL DEFAULT 0,      -- 最终审批数量（可能调整建议量）
    -- 审批域关联
    approval_ticket_id VARCHAR(64),
    remark        VARCHAR(255),
    created_by    VARCHAR(64),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_req_no UNIQUE (req_no)
);
CREATE INDEX idx_cxky_req_sku ON sc_cxky_replenish_req(sku_code, warehouse_id);
CREATE INDEX idx_cxky_req_status ON sc_cxky_replenish_req(status);

-- ② 预测模型参数（算法参数与系数管理——算法主权从 BI 迁过来的第一步）
CREATE TABLE sc_cxky_forecast_param (
    param_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    param_key    VARCHAR(64) NOT NULL,         -- WEIGHT_7D / WEIGHT_14D / WEIGHT_30D /
                                                -- WEIGHT_60D / WEIGHT_90D / Z_DEFAULT
    param_value  DECIMAL(10,4) NOT NULL,
    remark       VARCHAR(255),
    updated_at   TIMESTAMP,
    CONSTRAINT uk_cxky_fc_param UNIQUE (param_key)
);

-- ③ OTB 预算（Open-to-Buy：周期 × 品类维度预算额度）
CREATE TABLE sc_cxky_otb_budget (
    budget_id    VARCHAR(64) NOT NULL PRIMARY KEY,
    period       VARCHAR(16) NOT NULL,          -- 2026-01（月度）
    category     VARCHAR(64) NOT NULL DEFAULT 'ALL',
    budget_amount DECIMAL(18,2) NOT NULL,       -- 预算总额
    used_amount  DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 已消耗
    currency     VARCHAR(8) NOT NULL DEFAULT 'CNY',
    status       VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP,
    CONSTRAINT uk_cxky_otb_period UNIQUE (period, category)
);

-- ④ outbox：补货需求事件（→ 采购域）
CREATE TABLE sc_cxky_planning_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);

-- ⑤ 种子：预测参数（7/14/30/60/90 加权 × z 值）
INSERT INTO sc_cxky_forecast_param (param_id, param_key, param_value, remark, updated_at) VALUES
('fp-w7',  'WEIGHT_7D',  0.4000, '近 7 天销量权重（近期优先）', NOW()),
('fp-w14', 'WEIGHT_14D', 0.2500, '近 14 天销量权重', NOW()),
('fp-w30', 'WEIGHT_30D', 0.2000, '近 30 天销量权重', NOW()),
('fp-w60', 'WEIGHT_60D', 0.1000, '近 60 天销量权重', NOW()),
('fp-w90', 'WEIGHT_90D', 0.0500, '近 90 天销量权重', NOW()),
('fp-z',   'Z_DEFAULT',  1.5000, 'z 值默认安全系数（约 93% 服务水平）', NOW());

-- ⑥ 种子：OTB 预算（当前月 ALL 品类 500 万）
INSERT INTO sc_cxky_otb_budget (budget_id, period, category, budget_amount, used_amount, currency, status, created_at)
VALUES ('otb-2026-12', '2026-12', 'ALL', 5000000.00, 0, 'CNY', 'ACTIVE', NOW());
