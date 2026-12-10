package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.IdentityStatus;
import cn.chenxiky.iam.domain.model.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * identity 主表 PO。表名前缀 sc_cxky_ 全局统一。
 * 枚举默认按 name 存储（MyBatis 的 EnumTypeHandler），兼容原 JPA @Enumerated(STRING) 的数据。
 */
@TableName("sc_cxky_identity")
public class IdentityEntity {
    @TableId
    private String identityId;
    private IdType idType;
    private String name;
    private String mobile;
    private String orgId;
    private String deptId;
    private IdentityStatus status;

    public IdentityEntity() {}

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
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public IdType getIdType() { return idType; }
    public void setIdType(IdType idType) { this.idType = idType; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }
    public String getOrgId() { return orgId; }
    public void setOrgId(String orgId) { this.orgId = orgId; }
    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }
    public IdentityStatus getStatus() { return status; }
    public void setStatus(IdentityStatus status) { this.status = status; }
}
