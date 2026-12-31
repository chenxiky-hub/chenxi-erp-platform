-- 晨溪 ERP · 物流域（V1）。
-- 主链路：已出库（消费履约 ShippedEvent，trackingNo 衔接）→ 选商 → 面单 →
-- 上网 → 运输 → 清关 → 签收；异常轨迹预警；运费三段（预估/实际/对账）。

-- ① 运单 Shipment（物流域核心聚合）
CREATE TABLE sc_cxky_shipment (
    shipment_id   VARCHAR(64) NOT NULL PRIMARY KEY,
    shipment_no   VARCHAR(64) NOT NULL,
    -- 与履约域衔接
    outbound_no   VARCHAR(64) NOT NULL,            -- 履约出库单号
    tracking_no   VARCHAR(64) NOT NULL,            -- 衔接键（D8 解法）
    sc_order_no   VARCHAR(64),
    warehouse_id  VARCHAR(64),
    destination_country VARCHAR(32),
    -- 物流商与运输方式（简化自 ship_mode 41 列）
    carrier_code  VARCHAR(64) NOT NULL,            -- 物流商编码
    ship_mode     VARCHAR(32) NOT NULL DEFAULT 'STANDARD',  -- STANDARD/EXPRESS/ECONOMY
    -- 状态机：CREATED→LABELED→IN_TRANSIT→DELIVERED；EXCEPTION 异常态可恢复
    status        VARCHAR(32) NOT NULL,
    -- 面单
    label_url     VARCHAR(512),
    labeled_at    TIMESTAMP,
    -- 轨迹
    last_track_status VARCHAR(64),
    last_track_desc   VARCHAR(255),
    last_track_at     TIMESTAMP,
    delivered_at  TIMESTAMP,
    -- 异常
    exception_code   VARCHAR(32),                  -- STALLED/LOST/CUSTOMS_HOLD/RETURNED
    exception_desc   VARCHAR(255),
    exception_at     TIMESTAMP,
    remark        VARCHAR(255),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_shipment_no UNIQUE (shipment_no),
    CONSTRAINT uk_cxky_shipment_tracking UNIQUE (tracking_no)
);
CREATE INDEX idx_cxky_ship_outbound ON sc_cxky_shipment(outbound_no);
CREATE INDEX idx_cxky_ship_status ON sc_cxky_shipment(status);
CREATE INDEX idx_cxky_ship_carrier ON sc_cxky_shipment(carrier_code, status);

-- ② 轨迹节点（append-only）
CREATE TABLE sc_cxky_tracking_event (
    event_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    tracking_no   VARCHAR(64) NOT NULL,
    node_status   VARCHAR(64) NOT NULL,            -- PICKED_UP/IN_TRANSIT/CUSTOMS/OUT_FOR_DELIVERY/DELIVERED/EXCEPTION
    node_desc     VARCHAR(255),
    location      VARCHAR(128),
    occurred_at   TIMESTAMP NOT NULL,
    created_at    TIMESTAMP
);
CREATE INDEX idx_cxky_track_no ON sc_cxky_tracking_event(tracking_no, occurred_at);

-- ③ 运费三段（预估 / 实际 / 对账——方案明确的三段口径）
CREATE TABLE sc_cxky_shipment_fee (
    fee_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    shipment_no   VARCHAR(64) NOT NULL,
    fee_type      VARCHAR(16) NOT NULL,            -- ESTIMATED预估 / ACTUAL实际 / RECONCILED对账
    amount        DECIMAL(18,2) NOT NULL,
    currency      VARCHAR(8) NOT NULL DEFAULT 'USD',
    -- 对账差异
    diff_amount   DECIMAL(18,2),                   -- RECONCILED 时 = ACTUAL - 上一段
    source        VARCHAR(255),                    -- 数据来源（承运商账单号等）
    created_at    TIMESTAMP,
    CONSTRAINT uk_cxky_fee UNIQUE (shipment_no, fee_type)
);

-- ④ outbox：轨迹异常 / 费用已对账事件
CREATE TABLE sc_cxky_logistics_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);

-- ⑤ 物流商主数据（简化）
CREATE TABLE sc_cxky_carrier (
    carrier_code  VARCHAR(64) NOT NULL PRIMARY KEY,
    carrier_name  VARCHAR(128) NOT NULL,
    support_modes VARCHAR(128) NOT NULL DEFAULT 'STANDARD,EXPRESS',  -- CSV
    status        VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    remark        VARCHAR(255)
);

-- ⑥ 种子：常用物流商
INSERT INTO sc_cxky_carrier (carrier_code, carrier_name, support_modes, status, remark) VALUES
('UPS',      'UPS 国际快递',     'STANDARD,EXPRESS', 'ACTIVE', '美区主力'),
('FEDEX',    'FedEx 联邦快递',   'STANDARD,EXPRESS', 'ACTIVE', '美区'),
('DHL',      'DHL 国际快递',     'EXPRESS',          'ACTIVE', '欧区'),
('USPS',     'USPS 美国邮政',    'ECONOMY',          'ACTIVE', '美区经济'),
('YANWEN',   '燕文物流',         'ECONOMY,STANDARD', 'ACTIVE', '跨境专线'),
('4PX',      '递四方',           'ECONOMY,STANDARD', 'ACTIVE', '跨境专线');
