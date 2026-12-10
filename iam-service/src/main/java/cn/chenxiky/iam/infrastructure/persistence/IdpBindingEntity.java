package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 外部身份绑定表。UNIQUE(idp_type, external_id) 防串号，由 DDL 约束保证。 */
@TableName("sc_cxky_idp_binding")
public class IdpBindingEntity {
    @TableId
    private String bindingId;
    private String identityId;
    private String idpType;
    private String externalId;
    private String externalOrgId;

    public IdpBindingEntity() {}

    public IdpBindingEntity(String bindingId, String identityId, String idpType,
                            String externalId, String externalOrgId) {
        this.bindingId = bindingId;
        this.identityId = identityId;
        this.idpType = idpType;
        this.externalId = externalId;
        this.externalOrgId = externalOrgId;
    }

    public String getBindingId() { return bindingId; }
    public void setBindingId(String bindingId) { this.bindingId = bindingId; }
    public String getIdentityId() { return identityId; }
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public String getIdpType() { return idpType; }
    public void setIdpType(String idpType) { this.idpType = idpType; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getExternalOrgId() { return externalOrgId; }
    public void setExternalOrgId(String externalOrgId) { this.externalOrgId = externalOrgId; }
}
