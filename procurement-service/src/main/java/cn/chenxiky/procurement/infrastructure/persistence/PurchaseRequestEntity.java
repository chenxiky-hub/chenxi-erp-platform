package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 请购单头 PO。 */
@TableName("sc_cxky_pr")
public class PurchaseRequestEntity {
    @TableId
    private String prId;
    private String prNo;
    private String requisitionId;
    private String status;
    private String createdBy;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PurchaseRequestEntity() {}

    public String getPrId() { return prId; }
    public void setPrId(String v) { this.prId = v; }
    public String getPrNo() { return prNo; }
    public void setPrNo(String v) { this.prNo = v; }
    public String getRequisitionId() { return requisitionId; }
    public void setRequisitionId(String v) { this.requisitionId = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String v) { this.createdBy = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
