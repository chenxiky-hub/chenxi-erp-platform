package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.IdentityStatus;
import cn.chenxiky.iam.domain.model.IdType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** identity 主表实体。表名前缀 sc_cxky_ 全局统一。 */
@Entity
@Table(name = "sc_cxky_identity")
public class IdentityEntity {
    @Id
    private String identityId;
    @Enumerated(EnumType.STRING)
    private IdType idType;
    private String name;
    private String mobile;
    private String orgId;
    private String deptId;
    @Enumerated(EnumType.STRING)
    private IdentityStatus status;

    protected IdentityEntity() {}

    public IdentityEntity(String identityId, IdType idType, String name, String mobile,
                          String orgId, String deptId, IdentityStatus status) {
        this.identityId = identityId;
        this.idType = idType;
        this.name = name;
        this.mobile = mobile;
        this.orgId = orgId;
        this.deptId = deptId;
        this.status = status;
    }

    public String getIdentityId() { return identityId; }
    public IdType getIdType() { return idType; }
    public String getName() { return name; }
    public String getMobile() { return mobile; }
    public String getOrgId() { return orgId; }
    public String getDeptId() { return deptId; }
    public IdentityStatus getStatus() { return status; }
    public void setStatus(IdentityStatus status) { this.status = status; }
}
