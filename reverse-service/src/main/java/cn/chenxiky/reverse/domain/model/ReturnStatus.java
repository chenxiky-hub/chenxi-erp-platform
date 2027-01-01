package cn.chenxiky.reverse.domain.model;

/**
 * 逆向状态机：
 * OPEN →(submit 审批)→ APPROVED →(needsReceive: 收货)→ RECEIVED
 *   →(退款: RETURN_REFUND/CLAIM)→ REFUNDED → CLOSED
 *   →(补发: REPLACE/REISSUE)→ RESHIPPED → CLOSED
 * OPEN →(审批驳回)→ REJECTED
 * REISSUE 特例：无需收货，APPROVED 直接 → RESHIPPED；CLAIM 特例：APPROVED 直接 → REFUNDED。
 */
public enum ReturnStatus {
    OPEN, APPROVED, RECEIVED, REFUNDED, RESHIPPED, CLOSED, REJECTED;

    public boolean terminal() {
        return this == CLOSED || this == REJECTED;
    }
}
