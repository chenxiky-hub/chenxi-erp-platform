package cn.chenxiky.finance.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Payment 付款单聚合根（供应商/物流商/平台付款）。
 * 与公共审批域联动：SUBMITTED 后走 PAYMENT 审批链（财务主管+总监双级）。
 */
public class Payment extends AggregateRoot<String> {

    private final String paymentId;
    private final String paymentNo;
    private final String payeeType;     // SUPPLIER / CARRIER / PLATFORM
    private final String payeeCode;
    private final String refType;       // PO / SHIPMENT_FEE / PLATFORM_BILL
    private final String refNo;
    private final BigDecimal amount;
    private final String currency;
    private PaymentStatus status;
    private Instant paidAt;
    private String remark;

    public Payment(String paymentId, String paymentNo, String payeeType, String payeeCode,
                   String refType, String refNo, BigDecimal amount, String currency, String remark) {
        if (paymentNo == null || paymentNo.isBlank()) throw new IllegalArgumentException("付款单号不能为空");
        if (payeeType == null || payeeType.isBlank()) throw new IllegalArgumentException("收款方类型必填");
        if (payeeCode == null || payeeCode.isBlank()) throw new IllegalArgumentException("收款方必填");
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("付款金额必须为正");
        this.paymentId = paymentId;
        this.paymentNo = paymentNo;
        this.payeeType = payeeType;
        this.payeeCode = payeeCode;
        this.refType = refType;
        this.refNo = refNo;
        this.amount = amount;
        this.currency = currency == null || currency.isBlank() ? "CNY" : currency;
        this.remark = remark;
        this.status = PaymentStatus.DRAFT;
    }

    @Override
    public String id() { return paymentId; }

    /** 提交审批。 */
    public void submit() {
        if (status != PaymentStatus.DRAFT) {
            throw notAllowed("提交", PaymentStatus.DRAFT);
        }
        this.status = PaymentStatus.SUBMITTED;
    }

    /** 审批通过（审批域回写）。 */
    public void approve() {
        if (status != PaymentStatus.SUBMITTED) throw notAllowed("审批通过", PaymentStatus.SUBMITTED);
        this.status = PaymentStatus.APPROVED;
    }

    /** 审批驳回（终态）。 */
    public void reject(String reason) {
        if (status != PaymentStatus.SUBMITTED) throw notAllowed("驳回", PaymentStatus.SUBMITTED);
        this.status = PaymentStatus.REJECTED;
        this.remark = (remark == null ? "" : remark) + " [驳回：" + reason + "]";
    }

    /** 完成支付（终态）。 */
    public void pay() {
        if (status != PaymentStatus.APPROVED) throw notAllowed("支付", PaymentStatus.APPROVED);
        this.status = PaymentStatus.PAID;
        this.paidAt = Instant.now();
    }

    private IllegalStateException notAllowed(String action, PaymentStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    public String getPaymentId() { return paymentId; }
    public String getPaymentNo() { return paymentNo; }
    public String getPayeeType() { return payeeType; }
    public String getPayeeCode() { return payeeCode; }
    public String getRefType() { return refType; }
    public String getRefNo() { return refNo; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public Instant getPaidAt() { return paidAt; }
    public String getRemark() { return remark; }

    public void loadStatus(PaymentStatus s) { this.status = s; }
    public void loadPaidAt(Instant t) { this.paidAt = t; }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
}
