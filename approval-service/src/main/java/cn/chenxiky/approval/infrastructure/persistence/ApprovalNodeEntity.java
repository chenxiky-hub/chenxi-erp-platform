package cn.chenxiky.approval.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_approval_node")
public class ApprovalNodeEntity {
    @TableId
    private String nodeId;
    private String ticketId;
    private Integer seq;
    private String requiredRole;
    private String approverId;
    private String action;
    private String comment;
    private LocalDateTime actedAt;

    public ApprovalNodeEntity() {}

    public String getNodeId() { return nodeId; }
    public void setNodeId(String v) { this.nodeId = v; }
    public String getTicketId() { return ticketId; }
    public void setTicketId(String v) { this.ticketId = v; }
    public Integer getSeq() { return seq; }
    public void setSeq(Integer v) { this.seq = v; }
    public String getRequiredRole() { return requiredRole; }
    public void setRequiredRole(String v) { this.requiredRole = v; }
    public String getApproverId() { return approverId; }
    public void setApproverId(String v) { this.approverId = v; }
    public String getAction() { return action; }
    public void setAction(String v) { this.action = v; }
    public String getComment() { return comment; }
    public void setComment(String v) { this.comment = v; }
    public LocalDateTime getActedAt() { return actedAt; }
    public void setActedAt(LocalDateTime v) { this.actedAt = v; }
}
