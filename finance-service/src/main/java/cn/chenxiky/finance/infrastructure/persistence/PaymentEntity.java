package cn.chenxiky.finance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_payment")
public class PaymentEntity {
    @TableId
    private String paymentId;
    private String paymentNo;
    private String payeeType;
    private String payeeCode;
    private String refType;
    private String refNo;
    private BigDecimal amount;
    private String currency;
    private String status;
    private LocalDateTime paidAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String v) { this.paymentId = v; }
    public String getPaymentNo() { return paymentNo; }
    public void setPaymentNo(String v) { this.paymentNo = v; }
    public String getPayeeType() { return payeeType; }
    public void setPayeeType(String v) { this.payeeType = v; }
    public String getPayeeCode() { return payeeCode; }
    public void setPayeeCode(String v) { this.payeeCode = v; }
    public String getRefType() { return refType; }
    public void setRefType(String v) { this.refType = v; }
    public String getRefNo() { return refNo; }
    public void setRefNo(String v) { this.refNo = v; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal v) { this.amount = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime v) { this.paidAt = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
