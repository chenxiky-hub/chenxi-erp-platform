package cn.chenxiky.approval.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_approval_ticket")
public class ApprovalTicketEntity {
    @TableId
    private String ticketId;
    private String bizType;
    private String bizId;
    private String bizNo;
    private BigDecimal amount;
    private String currency;
    private String submitterId;
    private String summary;
    private Integer nodeIndex;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public ApprovalTicketEntity() {}

    public String getTicketId() { return ticketId; }
    public void setTicketId(String v) { this.ticketId = v; }
    public String getBizType() { return bizType; }
    public void setBizType(String v) { this.bizType = v; }
    public String getBizId() { return bizId; }
    public void setBizId(String v) { this.bizId = v; }
    public String getBizNo() { return bizNo; }
    public void setBizNo(String v) { this.bizNo = v; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal v) { this.amount = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public String getSubmitterId() { return submitterId; }
    public void setSubmitterId(String v) { this.submitterId = v; }
    public String getSummary() { return summary; }
    public void setSummary(String v) { this.summary = v; }
    public Integer getNodeIndex() { return nodeIndex; }
    public void setNodeIndex(Integer v) { this.nodeIndex = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
