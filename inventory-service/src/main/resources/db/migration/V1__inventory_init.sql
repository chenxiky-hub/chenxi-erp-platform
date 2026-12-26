-- 晨溪 ERP · 库存域（V1）。
-- 库存唯一主权：四口径（可用 available / 在途 inbound / 占用 occupied / 锁定 locked）
-- 设计原则：口径只在本域定义与变更，跨域只通过事件与接口（禁止直读）。

-- ① StockItem 库存主表：SKU × 仓库 唯一身份
CREATE TABLE sc_cxky_stock_item (
    item_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    sku_code      VARCHAR(64) NOT NULL,            -- SKU 编码（商品域 pdmGoodsCode 关联）
    warehouse_id  VARCHAR(64) NOT NULL,            -- 仓库（含海外仓）
    qty_available INT NOT NULL DEFAULT 0,          -- 可用
    qty_inbound   INT NOT NULL DEFAULT 0,          -- 在途（采购已下单未到货）
    qty_occupied  INT NOT NULL DEFAULT 0,          -- 占用（订单已分配未出库）
    qty_locked    INT NOT NULL DEFAULT 0,          -- 锁定（巡检/质检/冻结）
    reorder_point INT NOT NULL DEFAULT 0,          -- 再订货点（可用 ≤ 此值发事件）
    batch_no      VARCHAR(64),                     -- 当前批次（简化：主批次）
    status        VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',   -- ACTIVE/FROZEN
    version       BIGINT NOT NULL DEFAULT 0,       -- 乐观锁（并发扣减）
    remark        VARCHAR(255),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_stock_sku_wh UNIQUE (sku_code, warehouse_id)
);
CREATE INDEX idx_cxky_stock_sku ON sc_cxky_stock_item(sku_code);
CREATE INDEX idx_cxky_stock_wh ON sc_cxky_stock_item(warehouse_id);

-- ② 仓库主数据（简化版：仓编码 + 类型）
CREATE TABLE sc_cxky_warehouse (
    warehouse_id VARCHAR(64) NOT NULL PRIMARY KEY,
    wh_code      VARCHAR(64) NOT NULL,
    wh_name      VARCHAR(128) NOT NULL,
    wh_type      VARCHAR(16) NOT NULL DEFAULT 'SELF',   -- SELF自办仓 / OVERSEAS海外仓 / THREEPL三方仓 / FBA
    country      VARCHAR(32),
    status       VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP,
    CONSTRAINT uk_cxky_wh_code UNIQUE (wh_code)
);

-- ③ 库存流水（append-only：每次口径变更一条，审计与账实巡检依据）
CREATE TABLE sc_cxky_stock_movement (
    movement_id  VARCHAR(64) NOT NULL PRIMARY KEY,
    item_id      VARCHAR(64) NOT NULL,
    sku_code     VARCHAR(64) NOT NULL,
    warehouse_id VARCHAR(64) NOT NULL,
    movement_type VARCHAR(32) NOT NULL,        -- INBOUND入库 / OUTBOUND出库 / OCCUPY占用 /
                                              -- RELEASE释放 / LOCK锁定 / UNLOCK解锁 / ADJUST调整
    qty_delta    INT NOT NULL,                 -- 带符号变化量
    ref_type     VARCHAR(32),                  -- 关联单据类型（PO/ORDER/ADJUST…）
    ref_id       VARCHAR(64),                  -- 关联单据号
    idempotency_key VARCHAR(128),              -- 幂等键（调用方单据号+动作，防重放）
    operator     VARCHAR(64),
    remark       VARCHAR(255),
    created_at   TIMESTAMP,
    CONSTRAINT uk_cxky_movement_idem UNIQUE (idempotency_key)
);
CREATE INDEX idx_cxky_movement_item ON sc_cxky_stock_movement(item_id, created_at);
CREATE INDEX idx_cxky_movement_ref ON sc_cxky_stock_movement(ref_type, ref_id);

-- ④ outbox：库存领域事件（库存已变更 / 触及再订货点）
CREATE TABLE sc_cxky_inventory_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);
CREATE INDEX idx_cxky_inv_outbox_pub ON sc_cxky_inventory_outbox(published_at);

-- ⑤ 种子：示例仓库
INSERT INTO sc_cxky_warehouse (warehouse_id, wh_code, wh_name, wh_type, country, status, created_at)
VALUES
('wh-01', 'SZ-MAIN', '深圳主仓',   'SELF',     'CN', 'ACTIVE', NOW()),
('wh-02', 'US-EAST', '美东海外仓', 'OVERSEAS', 'US', 'ACTIVE', NOW()),
('wh-03', '3PL-CA',  '加州三方仓', 'THREEPL',  'US', 'ACTIVE', NOW());
