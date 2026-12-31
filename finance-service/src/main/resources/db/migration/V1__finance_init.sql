-- 晨溪 ERP · 财务域（V1）。
-- 主链路：拉平台账单 → 按 scOrderNo 三单核对（订单 vs 账单 vs 物流费）
-- → 差异归类 → 算实际毛利 → 付款。
-- 对账主键：scOrderNo（跨系统全程，方案明确）。

-- ① 平台账单（多平台接入：Amazon/eBay/Temu 结算明细）
CREATE TABLE sc_cxky_platform_bill (
    bill_id       VARCHAR(64) NOT NULL PRIMARY KEY,
    platform      VARCHAR(32) NOT NULL,
    sc_order_no   VARCHAR(64) NOT NULL,           -- 对账主键
    shop_id       VARCHAR(64),
    -- 账单金额（计价口径）
    gross_amount  DECIMAL(18,2) NOT NULL,         -- 平台总收入（含运费收入）
    commission    DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 平台佣金
    ads_fee       DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 广告费
    fba_fee       DECIMAL(18,2) NOT NULL DEFAULT 0,   -- FBA/履约费
    storage_fee   DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 仓储费
    refund_amount DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 退款
    tax_fee       DECIMAL(18,2) NOT NULL DEFAULT 0,   -- 税费
    net_amount    DECIMAL(18,2) NOT NULL,         -- 平台净结算 = gross - 各项扣减
    currency      VARCHAR(8) NOT NULL DEFAULT 'USD',
    bill_period   VARCHAR(16),                    -- 账期 2026-12
    raw_ref       VARCHAR(128),                   -- 平台原始单据号（追溯）
    received_at   TIMESTAMP,
    CONSTRAINT uk_cxky_bill UNIQUE (platform, sc_order_no, raw_ref)
);
CREATE INDEX idx_cxky_bill_scno ON sc_cxky_platform_bill(sc_order_no);
CREATE INDEX idx_cxky_bill_period ON sc_cxky_platform_bill(platform, bill_period);

-- ② 对账单（三单核对结果，reconciliationStatus 1 一致 / 2 不一致——方案口径）
CREATE TABLE sc_cxky_reconciliation (
    recon_id      VARCHAR(64) NOT NULL PRIMARY KEY,
    sc_order_no   VARCHAR(64) NOT NULL,           -- 对账主键
    platform      VARCHAR(32) NOT NULL,
    -- 三单金额快照
    order_amount  DECIMAL(18,2),                  -- ① 订单总额（交易域）
    bill_net      DECIMAL(18,2),                  -- ② 平台净结算（账单）
    logistics_fee DECIMAL(18,2),                  -- ③ 物流实际运费（物流域）
    currency      VARCHAR(8) NOT NULL DEFAULT 'USD',
    -- 实际毛利 = 账单净结算 - 物流运费（OMS 算预估、FMS 算实际——口径对齐点）
    gross_profit  DECIMAL(18,2),
    -- 核对结果（方案：1 一致 / 2 不一致）
    recon_status  INT NOT NULL,                   -- 1 一致 / 2 不一致
    -- 差异归类（不一致时）
    diff_type     VARCHAR(32),                    -- BILL_MISSING账单缺失 / ORDER_MISSING订单缺失
                                                -- / AMOUNT_MISMATCH金额不符 / FEE_MISSING物流费缺失
    diff_amount   DECIMAL(18,2),                  -- 差异金额（账单-订单，或物流费缺额）
    diff_detail   VARCHAR(512),                   -- 差异明细
    recon_at      TIMESTAMP,
    created_at    TIMESTAMP,
    CONSTRAINT uk_cxky_recon UNIQUE (sc_order_no, platform)
);
CREATE INDEX idx_cxky_recon_status ON sc_cxky_reconciliation(recon_status, platform);

-- ③ 付款单（供应商/物流商付款——PO/运费账单到期）
CREATE TABLE sc_cxky_payment (
    payment_id    VARCHAR(64) NOT NULL PRIMARY KEY,
    payment_no    VARCHAR(64) NOT NULL,
    payee_type    VARCHAR(16) NOT NULL,           -- SUPPLIER供应商 / CARRIER物流商 / PLATFORM平台
    payee_code    VARCHAR(64) NOT NULL,
    ref_type      VARCHAR(32),                    -- PO / SHIPMENT_FEE / PLATFORM_BILL
    ref_no        VARCHAR(64),
    amount        DECIMAL(18,2) NOT NULL,
    currency      VARCHAR(8) NOT NULL DEFAULT 'CNY',
    -- 状态机：DRAFT→SUBMITTED→APPROVED→PAID / REJECTED
    status        VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    paid_at       TIMESTAMP,
    remark        VARCHAR(255),
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,
    CONSTRAINT uk_cxky_pay_no UNIQUE (payment_no)
);
CREATE INDEX idx_cxky_pay_ref ON sc_cxky_payment(ref_type, ref_no);

-- ④ outbox：对账完成 / 付款事件
CREATE TABLE sc_cxky_finance_outbox (
    event_id     VARCHAR(64) NOT NULL PRIMARY KEY,
    aggregate_id VARCHAR(64) NOT NULL,
    payload      TEXT NOT NULL,
    occurred_at  TIMESTAMP,
    published_at TIMESTAMP
);
