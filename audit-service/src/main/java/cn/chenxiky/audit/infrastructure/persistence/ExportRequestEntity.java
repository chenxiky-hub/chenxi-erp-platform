package cn.chenxiky.audit.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_export_request")
public class ExportRequestEntity {
    @TableId
    private String exportId;
    private String exportNo;
    private String requesterId;
    private String domain;
    private String entityScope;
    private String reason;
    private String status;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private LocalDateTime executedAt;
    private Integer rowCount;
    private String watermark;
    private LocalDateTime createdAt;

    public String getExportId() { return exportId; }
    public void setExportId(String v) { this.exportId = v; }
    public String getExportNo() { return exportNo; }
    public void setExportNo(String v) { this.exportNo = v; }
    public String getRequesterId() { return requesterId; }
    public void setRequesterId(String v) { this.requesterId = v; }
    public String getDomain() { return domain; }
    public void setDomain(String v) { this.domain = v; }
    public String getEntityScope() { return entityScope; }
    public void setEntityScope(String v) { this.entityScope = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String v) { this.approvedBy = v; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime v) { this.approvedAt = v; }
    public LocalDateTime getExecutedAt() { return executedAt; }
    public void setExecutedAt(LocalDateTime v) { this.executedAt = v; }
    public Integer getRowCount() { return rowCount; }
    public void setRowCount(Integer v) { this.rowCount = v; }
    public String getWatermark() { return watermark; }
    public void setWatermark(String v) { this.watermark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
