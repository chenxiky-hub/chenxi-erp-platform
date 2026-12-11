package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 用户-角色分配 PO（联合主键）。 */
@TableName("sc_cxky_user_role")
public class UserRoleEntity {
    private String identityId;
    private String roleId;
    private LocalDateTime grantedAt;

    public UserRoleEntity() {}

    public UserRoleEntity(String identityId, String roleId, LocalDateTime grantedAt) {
        this.identityId = identityId;
        this.roleId = roleId;
        this.grantedAt = grantedAt;
    }

    public String getIdentityId() { return identityId; }
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public String getRoleId() { return roleId; }
    public void setRoleId(String roleId) { this.roleId = roleId; }
    public LocalDateTime getGrantedAt() { return grantedAt; }
    public void setGrantedAt(LocalDateTime grantedAt) { this.grantedAt = grantedAt; }
}
