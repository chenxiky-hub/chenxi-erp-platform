package cn.chenxiky.aigw.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_tool_call")
public class ToolCallEntity {
    @TableId
    private String callId;
    private String toolName;
    private String caller;
    private String arguments;
    private String callStatus;
    private String result;
    private String errorMessage;
    private String approvalTicketId;
    private BigDecimal cost;
    private Integer latencyMs;
    private LocalDateTime occurredAt;

    public String getCallId() { return callId; }
    public void setCallId(String v) { this.callId = v; }
    public String getToolName() { return toolName; }
    public void setToolName(String v) { this.toolName = v; }
    public String getCaller() { return caller; }
    public void setCaller(String v) { this.caller = v; }
    public String getArguments() { return arguments; }
    public void setArguments(String v) { this.arguments = v; }
    public String getCallStatus() { return callStatus; }
    public void setCallStatus(String v) { this.callStatus = v; }
    public String getResult() { return result; }
    public void setResult(String v) { this.result = v; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String v) { this.errorMessage = v; }
    public String getApprovalTicketId() { return approvalTicketId; }
    public void setApprovalTicketId(String v) { this.approvalTicketId = v; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal v) { this.cost = v; }
    public Integer getLatencyMs() { return latencyMs; }
    public void setLatencyMs(Integer v) { this.latencyMs = v; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime v) { this.occurredAt = v; }
}
