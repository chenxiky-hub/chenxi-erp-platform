package cn.chenxiky.iam.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.iam.domain.event.RoleMenusChangedEvent;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Role 聚合根：RBAC 的授权载体。角色挂菜单（含按钮权限节点），用户挂角色。
 *
 * <p>不变量：
 * <ul>
 *   <li>roleCode 唯一且不可变——它是 JWT claims 与权限校验的稳定锚点</li>
 *   <li>built_in 角色（如 admin）不可删除、不可停用，只能改菜单与名称</li>
 *   <li>停用角色立即生效于新签发 token（旧 token 撤销由应用层负责）</li>
 * </ul>
 */
public class Role extends AggregateRoot<String> {

    private final String roleId;
    private final String roleCode;
    private String roleName;
    private int roleSort;
    private RoleStatus status;
    private String remark;
    private final boolean builtIn;
    private final Set<String> menuIds = new LinkedHashSet<>();

    public Role(String roleId, String roleCode, String roleName, int roleSort,
                RoleStatus status, String remark, boolean builtIn) {
        if (roleCode == null || roleCode.isBlank()) throw new IllegalArgumentException("roleCode 不能为空");
        if (roleName == null || roleName.isBlank()) throw new IllegalArgumentException("roleName 不能为空");
        this.roleId = roleId;
        this.roleCode = roleCode;
        this.roleName = roleName;
        this.roleSort = roleSort;
        this.status = status;
        this.remark = remark;
        this.builtIn = builtIn;
    }

    @Override
    public String id() {
        return roleId;
    }

    public String getRoleCode() { return roleCode; }
    public String getRoleName() { return roleName; }
    public int getRoleSort() { return roleSort; }
    public RoleStatus getStatus() { return status; }
    public String getRemark() { return remark; }
    public boolean isBuiltIn() { return builtIn; }
    public List<String> getMenuIds() { return List.copyOf(menuIds); }

    public void update(String roleName, Integer roleSort, String remark) {
        if (roleName != null && !roleName.isBlank()) this.roleName = roleName;
        if (roleSort != null) this.roleSort = roleSort;
        if (remark != null) this.remark = remark;
    }

    public void disable() {
        if (builtIn) throw new IllegalStateException("内置角色不可停用：" + roleCode);
        this.status = RoleStatus.DISABLED;
    }

    public void enable() {
        this.status = RoleStatus.ACTIVE;
    }

    /**
     * 整体替换菜单授权（幂等）：前后差异触发领域事件，应用层据此撤销相关用户 token。
     */
    public void replaceMenus(List<String> newMenuIds) {
        Set<String> incoming = new LinkedHashSet<>(newMenuIds == null ? List.of() : newMenuIds);
        boolean changed = !incoming.equals(this.menuIds);
        this.menuIds.clear();
        this.menuIds.addAll(incoming);
        if (changed) {
            registerEvent(new RoleMenusChangedEvent(
                    DomainEvent.meta(), roleId, roleCode, Instant.now()));
        }
    }

    /** 菜单集合直接加载用（仓储重建聚合，不触发事件）。 */
    public void loadMenus(List<String> menuIds) {
        this.menuIds.clear();
        if (menuIds != null) this.menuIds.addAll(menuIds);
    }

    /** 角色是否生效：停用角色不再参与授权。 */
    public boolean canGrant() {
        return status == RoleStatus.ACTIVE;
    }
}
