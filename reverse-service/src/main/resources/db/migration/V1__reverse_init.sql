-- 逆向域初始化：退货单聚合（append 友好 + 状态机推进留痕字段）。
CREATE TABLE sc_cxky_return_order (
    return_id     VARCHAR(64)  NOT NULL PRIMARY KEY,
    return_no     VARCHAR(48)  NOT NULL,
    return_type   VARCHAR(20)  NOT NULL,           -- RETURN_REFUND / REPLACE / REISSUE / CLAIM
    sc_order_no   VARCHAR(64)  NOT NULL,           -- 统一对账主键（贯穿正向链路）
    platform      VARCHAR(32)  NOT NULL,
    sku_code      VARCHAR(64)  NOT NULL,
    qty           INT          NOT NULL,
    amount        DECIMAL(12,2) NOT NULL DEFAULT 0,
    currency      VARCHAR(8)   NOT NULL DEFAULT 'CNY',
    reason        VARCHAR(255),
    status        VARCHAR(20)  NOT NULL,           -- OPEN/APPROVED/RECEIVED/REFUNDED/RESHIPPED/CLOSED/REJECTED
    approval_id   VARCHAR(64),
    tracking_no   VARCHAR(64),                     -- 回传运单号（买家寄回）
    reship_no     VARCHAR(64),                     -- 补发/换货运单号
    remark        VARCHAR(255),
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_cxky_return_no UNIQUE (return_no)
);
CREATE INDEX idx_cxky_return_order_no ON sc_cxky_return_order (sc_order_no);
CREATE INDEX idx_cxky_return_status ON sc_cxky_return_order (status);
