-- 晨溪 ERP · 履约域（V1）。
-- 出库单主权：订单已支付 → 占用库存 → 出库单 → 拣货 → 标发 → 出库（trackingNo 衔接物流域）。

-- ① 出库单（履约域核心聚合）
CREATE TABLE sc_cxky_outbound (
    outbound_id   VARCHAR(64) NOT NULL PRIMARY KEY,
    outbound_no   VARCHAR(64) NOT NULL,
    order_id      VARCHAR(64) NOT NULL,            -- 交易域订单
    sc_order_no   VARCHAR(64) NOT NULL,            -- 对账主键透传
    shop_id       VARCHAR(64) NOT NULL,
    platform      VARCHAR(32) NOT NULL,
    warehouse_id  VARCHAR(64) NOT NULL,            -- 履约仓
    -- 状态机：CREATED→ALLOCATED(已占用)→PICKING→PICKED→SHIPPED→CANCELLED
    status        VARCHAR(32) NOT NULL,
    tracking_no   VARCHAR(64),                     -- 与物流域衔接键（标发时生成）
    shipped_at    TIMESTAMP,
    cancel_reason VARCHAR(255),
    remark        VARCHAR(255),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_outbound_no UNIQUE (outbound_no)
);
CREATE INDEX idx_cxky_outbound_order ON sc_cxky_outbound(order_id);
CREATE INDEX idx_cxky_outbound_status ON sc_cxky_outbound(status, warehouse_id);
CREATE INDEX idx_cxky_outbound_track ON sc_cxky_outbound(tracking_no);

-- ② 出库单行
CREATE TABLE sc_cxky_outbound_line (
    line_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    outbound_id  VARCHAR(64) NOT NULL,
    sku_code     VARCHAR(64) NOT NULL,
    qty          INT NOT NULL,
    picked_qty   INT NOT NULL DEFAULT 0,          -- 拣货实拣
    created_at   TIMESTAMP
);
CREATE INDEX idx_cxky_oline_out ON sc_cxky_outbound_line(outbound_id);

-- ③ outbox：已出库事件 / 占用失败事件
CREATE TABLE sc_cxky_fulfillment_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);
CREATE INDEX idx_cxky_ful_outbox_pub ON sc_cxky_fulfillment_outbox(published_at);
