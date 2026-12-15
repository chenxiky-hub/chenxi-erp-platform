package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 备货需求头 PO。 */
@TableName("sc_cxky_requisition")
public class RequisitionEntity {
    @TableId
    private String requisitionId;
    private String reqNo;
    private String source;
    private String status;
    private String createdBy;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public RequisitionEntity() {}

    public String getRequisitionId() { return requisitionId; }
    public void setRequisitionId(String v) { this.requisitionId = v; }
    public String getReqNo() { return reqNo; }
    public void setReqNo(String v) { this.reqNo = v; }
    public String getSource() { return source; }
    public void setSource(String v) { this.source = v; }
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
