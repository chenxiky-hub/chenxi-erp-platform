package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** PO 头 PO。 */
@TableName("sc_cxky_po")
public class PoEntity {
    @TableId
    private String poId;
    private String poNo;
    private String supplierId;
    private String currency;
    private String status;
    private String createdBy;
    private String approvalId;
    private String sealFileUrl;
    private java.time.LocalDate promisedDate;
    private String remark;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PoEntity() {}

    public String getPoId() { return poId; }
    public void setPoId(String poId) { this.poId = poId; }
    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getApprovalId() { return approvalId; }
    public void setApprovalId(String approvalId) { this.approvalId = approvalId; }
    public String getSealFileUrl() { return sealFileUrl; }
    public void setSealFileUrl(String sealFileUrl) { this.sealFileUrl = sealFileUrl; }
    public java.time.LocalDate getPromisedDate() { return promisedDate; }
    public void setPromisedDate(java.time.LocalDate v) { this.promisedDate = v; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
