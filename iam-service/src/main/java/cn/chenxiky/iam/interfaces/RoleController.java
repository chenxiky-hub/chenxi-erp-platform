package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.RoleApplicationService;
import cn.chenxiky.iam.domain.model.Role;
import cn.chenxiky.iam.domain.model.RoleStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 角色管理接口：CRUD + 菜单授权 + 用户分配。
 * 权限口径：system:role:*（PEP 前置校验规划中，当前登录态即可访问）。
 */
@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleApplicationService roleApp;

    public RoleController(RoleApplicationService roleApp) {
        this.roleApp = roleApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_system:role:list') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String status) {
        RoleStatus st = status == null ? null : RoleStatus.of(status);
        return R.ok(roleApp.listRoles(st).stream().map(this::toView).toList());
    }

    @GetMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_system:role:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String roleId) {
        return R.ok(toView(roleApp.getRole(roleId)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_system:role:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        Role role = roleApp.createRole(
                (String) body.get("roleCode"), (String) body.get("roleName"),
                body.get("roleSort") == null ? null : ((Number) body.get("roleSort")).intValue(),
                (String) body.get("remark"));
        return R.ok(toView(role));
    }

    @PutMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_system:role:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> update(@PathVariable String roleId, @RequestBody Map<String, Object> body) {
        Role role = roleApp.updateRole(roleId,
                (String) body.get("roleName"),
                body.get("roleSort") == null ? null : ((Number) body.get("roleSort")).intValue(),
                (String) body.get("remark"));
        return R.ok(toView(role));
    }

    @PostMapping("/{roleId}/disable")
    @PreAuthorize("hasAuthority('PERM_system:role:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> disable(@PathVariable String roleId) {
        return R.ok(toView(roleApp.disableRole(roleId)));
    }

    @PostMapping("/{roleId}/enable")
    @PreAuthorize("hasAuthority('PERM_system:role:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> enable(@PathVariable String roleId) {
        return R.ok(toView(roleApp.enableRole(roleId)));
    }

    @DeleteMapping("/{roleId}")
    @PreAuthorize("hasAuthority('PERM_system:role:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> delete(@PathVariable String roleId) {
        roleApp.deleteRole(roleId);
        return R.ok(null);
    }

    /** 菜单授权（整体替换）。 */
    @PutMapping("/{roleId}/menus")
    @PreAuthorize("hasAuthority('PERM_system:role:grant') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> grantMenus(@PathVariable String roleId,
                                             @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> menuIds = (List<String>) body.getOrDefault("menuIds", List.of());
        return R.ok(toView(roleApp.grantMenus(roleId, menuIds)));
    }

    @GetMapping("/{roleId}/menus")
    @PreAuthorize("hasAuthority('PERM_system:role:grant') or hasAuthority('ROLE_ADMIN')")
    public R<List<String>> roleMenuIds(@PathVariable String roleId) {
        return R.ok(roleApp.roleMenuIds(roleId));
    }

    /** 用户分配。 */
    @PostMapping("/{roleId}/identities/{identityId}")
    @PreAuthorize("hasAuthority('PERM_system:role:grant') or hasAuthority('ROLE_ADMIN')")
    public R<Void> assignIdentity(@PathVariable String roleId, @PathVariable String identityId) {
        roleApp.assignRoleToIdentity(identityId, roleId);
        return R.ok(null);
    }

    @DeleteMapping("/{roleId}/identities/{identityId}")
    @PreAuthorize("hasAuthority('PERM_system:role:grant') or hasAuthority('ROLE_ADMIN')")
    public R<Void> revokeIdentity(@PathVariable String roleId, @PathVariable String identityId) {
        roleApp.revokeRoleFromIdentity(identityId, roleId);
        return R.ok(null);
    }

    @GetMapping("/{roleId}/identities")
    @PreAuthorize("hasAuthority('PERM_system:role:grant') or hasAuthority('ROLE_ADMIN')")
    public R<List<String>> identitiesOfRole(@PathVariable String roleId) {
        return R.ok(roleApp.identitiesOfRole(roleId));
    }

    @GetMapping("/by-identity/{identityId}")
    @PreAuthorize("hasAuthority('PERM_system:role:list') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> rolesOfIdentity(@PathVariable String identityId) {
        return R.ok(roleApp.rolesOfIdentity(identityId).stream().map(this::toView).toList());
    }

    private Map<String, Object> toView(Role role) {
        return Map.of(
                "roleId", role.id(),
                "roleCode", role.getRoleCode(),
                "roleName", role.getRoleName(),
                "roleSort", role.getRoleSort(),
                "status", role.getStatus().code(),
                "remark", role.getRemark() == null ? "" : role.getRemark(),
                "builtIn", role.isBuiltIn(),
                "menuIds", role.getMenuIds());
    }
}
