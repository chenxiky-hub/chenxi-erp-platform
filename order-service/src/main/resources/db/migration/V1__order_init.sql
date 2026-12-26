-- 晨溪 ERP · 交易域（V1）。
-- 现状缺口：OMS 无统一订单主表（设计方案明确）——本域补上。
-- 对账主键：scOrderNo（跨系统对账全程用它）。

-- ① 统一订单主表（OMS 缺失的这张表）
CREATE TABLE sc_cxky_order (
    order_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    sc_order_no    VARCHAR(64) NOT NULL,           -- 统一订单号（对账主键）
    platform_order_no VARCHAR(128) NOT NULL,       -- 平台原始单号
    shop_id        VARCHAR(64) NOT NULL,           -- 平台店铺（商品域 masterdata）
    platform       VARCHAR(32) NOT NULL,           -- EBAY/AMAZON/TEMU/VC/OTHER
    status         VARCHAR(32) NOT NULL,           -- 状态机（见下）
    -- 收货人（清洗后标准格式）
    buyer_name     VARCHAR(128),
    buyer_phone    VARCHAR(32),
    country        VARCHAR(32),
    state          VARCHAR(64),
    city           VARCHAR(64),
    address        VARCHAR(512),
    postal_code    VARCHAR(32),
    -- 金额
    currency       VARCHAR(8)  NOT NULL DEFAULT 'USD',
    total_amount   DECIMAL(18,2) NOT NULL DEFAULT 0,
    -- 清洗信息
    clean_status   VARCHAR(16) NOT NULL DEFAULT 'CLEAN',   -- CLEAN/DIRTY/FIXED
    dirty_reason   VARCHAR(255),                   -- 脏单原因（清洗拒绝时）
    -- 状态时间线
    paid_at        TIMESTAMP,
    cancelled_at   TIMESTAMP,
    remark         VARCHAR(255),
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,
    CONSTRAINT uk_cxky_order_scno UNIQUE (sc_order_no)
);
CREATE INDEX idx_cxky_order_platform ON sc_cxky_order(platform, status);
CREATE INDEX idx_cxky_order_shop ON sc_cxky_order(shop_id);
CREATE INDEX idx_cxky_order_platno ON sc_cxky_order(platform_order_no);

-- ② 订单行
CREATE TABLE sc_cxky_order_line (
    line_id        VARCHAR(64) NOT NULL PRIMARY KEY,
    order_id       VARCHAR(64) NOT NULL,
    sku_code       VARCHAR(64) NOT NULL,           -- 统一 SKU（商品域映射后的内部码）
    platform_sku   VARCHAR(128),                   -- 平台原始 SKU（映射前）
    qty            INT NOT NULL,
    unit_price     DECIMAL(18,2) NOT NULL DEFAULT 0,
    line_amount    DECIMAL(18,2) NOT NULL DEFAULT 0,
    created_at     TIMESTAMP
);
CREATE INDEX idx_cxky_oline_order ON sc_cxky_order_line(order_id);

-- ③ 原始报文（接入层留存，清洗可追溯——平台 → 内部的原始数据）
CREATE TABLE sc_cxky_order_raw (
    raw_id         VARCHAR(64) NOT NULL PRIMARY KEY,
    platform       VARCHAR(32) NOT NULL,
    platform_order_no VARCHAR(128) NOT NULL,
    raw_payload    TEXT NOT NULL,                  -- 平台原始 JSON
    received_at    TIMESTAMP,
    processed      BOOLEAN NOT NULL DEFAULT FALSE  -- 清洗完成后置 TRUE
);
CREATE INDEX idx_cxky_raw_plat ON sc_cxky_order_raw(platform, platform_order_no);

-- ④ outbox：订单领域事件
CREATE TABLE sc_cxky_order_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);
CREATE INDEX idx_cxky_order_outbox_pub ON sc_cxky_order_outbox(published_at);
