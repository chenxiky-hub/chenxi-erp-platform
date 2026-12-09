package cn.chenxiky.iam.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** 授权授予表：五维策略扁平存储，source 存审批单 ID 可回溯。 */
@Entity
@Table(name = "sc_cxky_access_grant")
public class AccessGrantEntity {
    @Id
    private String grantId;
    private String identityId;
    private String dataScope;
    private String operations;
    private String fieldPolicy;
    private String purpose;
    private Instant expireAt;
    private String source;

    protected AccessGrantEntity() {}

    public AccessGrantEntity(String grantId, String identityId, String dataScope, String operations,
                             String fieldPolicy, String purpose, Instant expireAt, String source) {
        this.grantId = grantId;
        this.identityId = identityId;
        this.dataScope = dataScope;
        this.operations = operations;
        this.fieldPolicy = fieldPolicy;
        this.purpose = purpose;
        this.expireAt = expireAt;
        this.source = source;
    }

    public String getGrantId() { return grantId; }
    public String getIdentityId() { return identityId; }
    public String getDataScope() { return dataScope; }
    public String getOperations() { return operations; }
    public String getFieldPolicy() { return fieldPolicy; }
    public String getPurpose() { return purpose; }
    public Instant getExpireAt() { return expireAt; }
    public String getSource() { return source; }
}
