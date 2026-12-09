package cn.chenxiky.iam.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** 外部身份绑定表。UNIQUE(idp_type, external_id) 防串号。 */
@Entity
@Table(name = "sc_cxky_idp_binding",
        uniqueConstraints = @UniqueConstraint(name = "uk_cxky_idp_external",
                columnNames = {"idp_type", "external_id"}))
public class IdpBindingEntity {
    @Id
    private String bindingId;
    private String identityId;
    private String idpType;
    private String externalId;
    private String externalOrgId;

    protected IdpBindingEntity() {}

    public IdpBindingEntity(String bindingId, String identityId, String idpType,
                            String externalId, String externalOrgId) {
        this.bindingId = bindingId;
        this.identityId = identityId;
        this.idpType = idpType;
        this.externalId = externalId;
        this.externalOrgId = externalOrgId;
    }

    public String getBindingId() { return bindingId; }
    public String getIdentityId() { return identityId; }
    public String getIdpType() { return idpType; }
    public String getExternalId() { return externalId; }
    public String getExternalOrgId() { return externalOrgId; }
}
