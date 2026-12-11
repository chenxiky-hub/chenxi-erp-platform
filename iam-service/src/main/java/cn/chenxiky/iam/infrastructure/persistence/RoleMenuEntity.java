package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** 角色-菜单授权 PO（联合主键）。 */
@TableName("sc_cxky_role_menu")
public class RoleMenuEntity {
    private String roleId;
    private String menuId;
    private LocalDateTime grantedAt;

    public RoleMenuEntity() {}

    public RoleMenuEntity(String roleId, String menuId, LocalDateTime grantedAt) {
        this.roleId = roleId;
        this.menuId = menuId;
        this.grantedAt = grantedAt;
    }

    public String getRoleId() { return roleId; }
    public void setRoleId(String roleId) { this.roleId = roleId; }
    public String getMenuId() { return menuId; }
    public void setMenuId(String menuId) { this.menuId = menuId; }
    public LocalDateTime getGrantedAt() { return grantedAt; }
    public void setGrantedAt(LocalDateTime grantedAt) { this.grantedAt = grantedAt; }
}
