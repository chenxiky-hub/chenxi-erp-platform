package cn.chenxiky.audit.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_audit_log")
public class AuditLogEntity {
    @TableId
    private String logId;
    private String identityId;
    private String identityType;
    private String action;
    private String domain;
    private String entityRef;
    private String purpose;
    private Integer resultCount;
    private String exportRef;
    private String ip;
    private String userAgent;
    private LocalDateTime occurredAt;

    public String getLogId() { return logId; }
    public void setLogId(String v) { this.logId = v; }
    public String getIdentityId() { return identityId; }
    public void setIdentityId(String v) { this.identityId = v; }
    public String getIdentityType() { return identityType; }
    public void setIdentityType(String v) { this.identityType = v; }
    public String getAction() { return action; }
    public void setAction(String v) { this.action = v; }
    public String getDomain() { return domain; }
    public void setDomain(String v) { this.domain = v; }
    public String getEntityRef() { return entityRef; }
    public void setEntityRef(String v) { this.entityRef = v; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String v) { this.purpose = v; }
    public Integer getResultCount() { return resultCount; }
    public void setResultCount(Integer v) { this.resultCount = v; }
    public String getExportRef() { return exportRef; }
    public void setExportRef(String v) { this.exportRef = v; }
    public String getIp() { return ip; }
    public void setIp(String v) { this.ip = v; }
    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String v) { this.userAgent = v; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime v) { this.occurredAt = v; }
}
