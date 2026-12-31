package cn.chenxiky.audit.domain.model;

import java.time.Instant;

/**
 * AuditLog 访问留痕（append-only 值对象——不可变，只插入）。
 * 设计红线：审计者自己的访问也写留痕，本人不可删改。
 */
public class AuditLog {

    private final String logId;
    private final String identityId;
    private final String identityType;
    private final String action;      // READ_VIEW / READ_TIMELINE / EXPORT
    private final String domain;
    private final String entityRef;
    private final String purpose;     // 用途声明（留痕强制填写）
    private final Integer resultCount;
    private final String exportRef;
    private final String ip;
    private final String userAgent;
    private final Instant occurredAt;

    public AuditLog(String logId, String identityId, String identityType, String action,
                    String domain, String entityRef, String purpose, Integer resultCount,
                    String exportRef, String ip, String userAgent, Instant occurredAt) {
        if (identityId == null || identityId.isBlank()) throw new IllegalArgumentException("访问者身份必填");
        if (action == null || action.isBlank()) throw new IllegalArgumentException("动作必填");
        if (domain == null || domain.isBlank()) throw new IllegalArgumentException("域必填");
        if (purpose == null || purpose.isBlank()) throw new IllegalArgumentException("用途必填（留痕强制）");
        this.logId = logId;
        this.identityId = identityId;
        this.identityType = identityType;
        this.action = action;
        this.domain = domain;
        this.entityRef = entityRef;
        this.purpose = purpose;
        this.resultCount = resultCount;
        this.exportRef = exportRef;
        this.ip = ip;
        this.userAgent = userAgent;
        this.occurredAt = occurredAt == null ? Instant.now() : occurredAt;
    }

    public String getLogId() { return logId; }
    public String getIdentityId() { return identityId; }
    public String getIdentityType() { return identityType; }
    public String getAction() { return action; }
    public String getDomain() { return domain; }
    public String getEntityRef() { return entityRef; }
    public String getPurpose() { return purpose; }
    public Integer getResultCount() { return resultCount; }
    public String getExportRef() { return exportRef; }
    public String getIp() { return ip; }
    public String getUserAgent() { return userAgent; }
    public Instant getOccurredAt() { return occurredAt; }
}
