-- 晨溪 ERP · 商品域 + 主数据（V9）。
-- ① product：商品主数据（pdmGoodsCode 唯一身份）
-- ② masterdata BC：店铺 / 平台映射 / 币种（跨域共享主数据）

CREATE TABLE sc_cxky_product (
    product_id    VARCHAR(64) NOT NULL PRIMARY KEY,
    pdm_goods_code VARCHAR(64) NOT NULL,
    name          VARCHAR(255) NOT NULL,
    category      VARCHAR(128),
    attributes    TEXT,                          -- JSON key-value 属性体系
    qc_standard   VARCHAR(255),
    uom           VARCHAR(16) DEFAULT 'PCS',
    status        VARCHAR(32) NOT NULL,
    remark        VARCHAR(255),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_pdm_code UNIQUE (pdm_goods_code)
);
CREATE INDEX idx_cxky_product_status ON sc_cxky_product(status);
CREATE INDEX idx_cxky_product_category ON sc_cxky_product(category);

-- ===== masterdata BC =====

-- 店铺（平台店铺主数据）
CREATE TABLE sc_cxky_shop (
    shop_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    shop_code    VARCHAR(64) NOT NULL,
    shop_name    VARCHAR(128) NOT NULL,
    platform     VARCHAR(32) NOT NULL,           -- EBAY/AMAZON/TEMU/VC/OTHER
    site         VARCHAR(32),                    -- 站点（eBay US / Amazon DE…）
    currency     VARCHAR(8) DEFAULT 'USD',       -- 店铺结算币种
    status       VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',   -- ACTIVE/SUSPENDED/EXPIRED
    auth_expires DATE,                           -- 平台授权到期
    remark       VARCHAR(255),
    created_at   TIMESTAMP,
    CONSTRAINT uk_cxky_shop_code UNIQUE (shop_code)
);

-- 平台映射（内外编码翻译字典：SKU↔平台itemID、店铺↔site、币种↔平台币种、内部码↔外部码）
CREATE TABLE sc_cxky_platform_mapping (
    mapping_id   VARCHAR(64) NOT NULL PRIMARY KEY,
    map_type     VARCHAR(32) NOT NULL,           -- SKU_ITEM / SHOP_SITE / CURRENCY / GENERAL
    platform     VARCHAR(32) NOT NULL,
    internal_key VARCHAR(128) NOT NULL,          -- 内部编码（SKU / 币种码 / 店铺码）
    external_key VARCHAR(255) NOT NULL,          -- 外部编码（平台 itemID / site / 币种符号）
    ext_json     TEXT,                           -- 扩展（价格/变体等）
    status       VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP,
    updated_at   TIMESTAMP,
    CONSTRAINT uk_cxky_mapping UNIQUE (map_type, platform, internal_key)
);
CREATE INDEX idx_cxky_mapping_lookup ON sc_cxky_platform_mapping(map_type, platform, external_key);

-- 币种字典（全链路统一币种口径）
CREATE TABLE sc_cxky_currency (
    currency_code  VARCHAR(8) NOT NULL PRIMARY KEY,
    currency_name  VARCHAR(64) NOT NULL,
    symbol         VARCHAR(8) NOT NULL,          -- ¥ $ € £
    `precision`   INT NOT NULL DEFAULT 2,       -- 小数位（保留字转义）
    status         VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    remark         VARCHAR(255)
);

-- 币种种子（电商常用）
INSERT INTO sc_cxky_currency (currency_code, currency_name, symbol, `precision`, status) VALUES
('CNY', '人民币', '¥', 2, 'ACTIVE'),
('USD', '美元', '$', 2, 'ACTIVE'),
('EUR', '欧元', '€', 2, 'ACTIVE'),
('GBP', '英镑', '£', 2, 'ACTIVE'),
('JPY', '日元', '¥', 0, 'ACTIVE'),
('CAD', '加元', 'C$', 2, 'ACTIVE'),
('AUD', '澳元', 'A$', 2, 'ACTIVE'),
('MXN', '墨西哥比索', 'Mex$', 2, 'ACTIVE')
ON DUPLICATE KEY UPDATE currency_name = VALUES(currency_name);

-- 商品域 outbox
CREATE TABLE sc_cxky_product_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT,
    occurred_at  TIMESTAMP NOT NULL,
    published_at TIMESTAMP
);
