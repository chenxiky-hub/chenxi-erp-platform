package cn.chenxiky.reverse.domain.model;

import java.math.BigDecimal;

/**
 * 退货单聚合：逆向流程的唯一一致性边界。
 * 状态推进全部收口在聚合内（非法迁移抛 IllegalStateException）。
 */
public class ReturnOrder {

    private final String returnId;
    private final String returnNo;
    private final ReturnType type;
    private final String scOrderNo;
    private final String platform;
    private final String skuCode;
    private final int qty;
    private final BigDecimal amount;
    private final String currency;
    private final String reason;
    private ReturnStatus status;
    private String approvalId;
    private String trackingNo;
    private String reshipNo;
    private String remark;

    public ReturnOrder(String returnId, String returnNo, ReturnType type, String scOrderNo,
                       String platform, String skuCode, int qty, BigDecimal amount,
                       String currency, String reason, String remark) {
        if (qty <= 0) throw new IllegalArgumentException("逆向数量必须大于 0");
        if (amount == null || amount.signum() < 0) throw new IllegalArgumentException("逆向金额不能为负");
        this.returnId = returnId;
        this.returnNo = returnNo;
        this.type = type;
        this.scOrderNo = scOrderNo;
        this.platform = platform;
        this.skuCode = skuCode;
        this.qty = qty;
        this.amount = amount;
        this.currency = currency == null || currency.isBlank() ? "CNY" : currency;
        this.reason = reason;
        this.remark = remark;
        this.status = ReturnStatus.OPEN;
    }

    /** 全参重建（持久化恢复）。 */
    public ReturnOrder(String returnId, String returnNo, ReturnType type, String scOrderNo,
                       String platform, String skuCode, int qty, BigDecimal amount, String currency,
                       String reason, ReturnStatus status, String approvalId,
                       String trackingNo, String reshipNo, String remark) {
        this(returnId, returnNo, type, scOrderNo, platform, skuCode, qty, amount, currency, reason, remark);
        this.status = status;
        this.approvalId = approvalId;
        this.trackingNo = trackingNo;
        this.reshipNo = reshipNo;
    }

    // ===== 状态机 =====

    /** 提交审批：OPEN → 进入审批（状态仍 OPEN，等终态回写）。 */
    public void submit() {
        requireStatus(ReturnStatus.OPEN, "提交审批");
    }

    /** 审批通过（回写）：OPEN → APPROVED。 */
    public void approve(String approvalId) {
        requireStatus(ReturnStatus.OPEN, "审批通过");
        this.status = ReturnStatus.APPROVED;
        this.approvalId = approvalId;
    }

    /** 审批驳回（回写）：OPEN → REJECTED。 */
    public void reject(String approvalId) {
        requireStatus(ReturnStatus.OPEN, "审批驳回");
        this.status = ReturnStatus.REJECTED;
        this.approvalId = approvalId;
    }

    /** 收货（买家寄回）：APPROVED → RECEIVED（仅 RETURN_REFUND / REPLACE 需要）。 */
    public void receive(String trackingNo) {
        if (!type.needsReceive()) {
            throw new IllegalStateException(type + " 无需收货环节");
        }
        requireStatus(ReturnStatus.APPROVED, "收货");
        if (trackingNo == null || trackingNo.isBlank()) {
            throw new IllegalArgumentException("回传运单号不能为空");
        }
        this.status = ReturnStatus.RECEIVED;
        this.trackingNo = trackingNo;
    }

    /** 退款：RECEIVED → REFUNDED（RETURN_REFUND）；APPROVED → REFUNDED（CLAIM 直退）。 */
    public void refund() {
        if (!type.endsWithRefund()) {
            throw new IllegalStateException(type + " 不走退款环节");
        }
        requireStatus(type.needsReceive() ? ReturnStatus.RECEIVED : ReturnStatus.APPROVED, "退款");
        this.status = ReturnStatus.REFUNDED;
    }

    /** 补发/换货发出：RECEIVED → RESHIPPED（REPLACE）；APPROVED → RESHIPPED（REISSUE）。 */
    public void reship(String reshipNo) {
        if (type.endsWithRefund()) {
            throw new IllegalStateException(type + " 不走补发环节");
        }
        requireStatus(type.needsReceive() ? ReturnStatus.RECEIVED : ReturnStatus.APPROVED, "补发");
        if (reshipNo == null || reshipNo.isBlank()) {
            throw new IllegalArgumentException("补发运单号不能为空");
        }
        this.status = ReturnStatus.RESHIPPED;
        this.reshipNo = reshipNo;
    }

    /** 关单：REFUNDED / RESHIPPED → CLOSED。 */
    public void close(String remark) {
        requireAnyStatus(ReturnStatus.REFUNDED, ReturnStatus.RESHIPPED);
        this.status = ReturnStatus.CLOSED;
        if (remark != null && !remark.isBlank()) this.remark = remark;
    }

    private void requireStatus(ReturnStatus expect, String action) {
        if (status.terminal()) {
            throw new IllegalStateException("单据已终态（" + status + "），不可" + action);
        }
        if (status != expect) {
            throw new IllegalStateException("非法状态迁移：当前 " + status + "，" + action + " 需要 " + expect);
        }
    }

    private void requireAnyStatus(ReturnStatus... expects) {
        for (ReturnStatus s : expects) {
            if (status == s) return;
        }
        throw new IllegalStateException("非法状态迁移：当前 " + status);
    }

    // ===== getter =====

    public String getReturnId() { return returnId; }
    public String getReturnNo() { return returnNo; }
    public ReturnType getType() { return type; }
    public String getScOrderNo() { return scOrderNo; }
    public String getPlatform() { return platform; }
    public String getSkuCode() { return skuCode; }
    public int getQty() { return qty; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getReason() { return reason; }
    public ReturnStatus getStatus() { return status; }
    public String getApprovalId() { return approvalId; }
    public String getTrackingNo() { return trackingNo; }
    public String getReshipNo() { return reshipNo; }
    public String getRemark() { return remark; }
}
