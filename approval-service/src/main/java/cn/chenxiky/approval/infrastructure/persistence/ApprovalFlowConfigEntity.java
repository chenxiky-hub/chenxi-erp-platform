package cn.chenxiky.approval.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_approval_flow_config")
public class ApprovalFlowConfigEntity {
    @TableId
    private String configId;
    private String bizType;
    private String bizName;
    private String ticketPrefix;
    private String tiersJson;
    private Boolean enabled;
    private String remark;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ApprovalFlowConfigEntity() {}

    public String getConfigId() { return configId; }
    public void setConfigId(String v) { this.configId = v; }
    public String getBizType() { return bizType; }
    public void setBizType(String v) { this.bizType = v; }
    public String getBizName() { return bizName; }
    public void setBizName(String v) { this.bizName = v; }
    public String getTicketPrefix() { return ticketPrefix; }
    public void setTicketPrefix(String v) { this.ticketPrefix = v; }
    public String getTiersJson() { return tiersJson; }
    public void setTiersJson(String v) { this.tiersJson = v; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean v) { this.enabled = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String v) { this.updatedBy = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
