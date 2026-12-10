package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 授权授予表：五维策略扁平存储，source 存审批单 ID 可回溯。 */
@TableName("sc_cxky_access_grant")
public class AccessGrantEntity {
    @TableId
    private String grantId;
    private String identityId;
    private String dataScope;
    private String operations;
    private String fieldPolicy;
    private String purpose;
    private LocalDateTime expireAt;
    private String source;

    public AccessGrantEntity() {}

    public AccessGrantEntity(String grantId, String identityId, String dataScope, String operations,
                             String fieldPolicy, String purpose, Instant expireAt, String source) {
        this.expireAt = expireAt == null ? null : LocalDateTime.ofInstant(expireAt, ZoneOffset.UTC);
        this.grantId = grantId;
        this.identityId = identityId;
        this.dataScope = dataScope;
        this.operations = operations;
        this.fieldPolicy = fieldPolicy;
        this.purpose = purpose;
        this.source = source;
    }

    public String getGrantId() { return grantId; }
    public void setGrantId(String grantId) { this.grantId = grantId; }
    public String getIdentityId() { return identityId; }
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public String getDataScope() { return dataScope; }
    public void setDataScope(String dataScope) { this.dataScope = dataScope; }
    public String getOperations() { return operations; }
    public void setOperations(String operations) { this.operations = operations; }
    public String getFieldPolicy() { return fieldPolicy; }
    public void setFieldPolicy(String fieldPolicy) { this.fieldPolicy = fieldPolicy; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public Instant getExpireAt() { return expireAt == null ? null : expireAt.toInstant(ZoneOffset.UTC); }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
