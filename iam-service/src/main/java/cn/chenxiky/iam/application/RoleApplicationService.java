package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.event.RoleMenusChangedEvent;
import cn.chenxiky.iam.domain.model.Menu;
import cn.chenxiky.iam.domain.model.Role;
import cn.chenxiky.iam.domain.model.RoleStatus;
import cn.chenxiky.iam.domain.repository.MenuRepository;
import cn.chenxiky.iam.domain.repository.RoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 角色应用服务：角色 CRUD + 菜单授权 + 用户分配。
 * 授权面变化 → 领域事件（outbox）+ 该角色下用户 token 即时撤销。
 */
@Service
public class RoleApplicationService {

    private final RoleRepository roleRepository;
    private final MenuRepository menuRepository;
    private final cn.chenxiky.iam.infrastructure.cache.TokenBlacklist tokenBlacklist;

    public RoleApplicationService(RoleRepository roleRepository,
                                  MenuRepository menuRepository,
                                  cn.chenxiky.iam.infrastructure.cache.TokenBlacklist tokenBlacklist) {
        this.roleRepository = roleRepository;
        this.menuRepository = menuRepository;
        this.tokenBlacklist = tokenBlacklist;
    }

    public List<Role> listRoles(RoleStatus status) {
        return roleRepository.findAll(status);
    }

    public Role getRole(String roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new BizException(404, "角色不存在"));
    }

    @Transactional
    public Role createRole(String roleCode, String roleName, Integer roleSort, String remark) {
        if (roleRepository.existsByCode(roleCode)) {
            throw new BizException(409, "角色编码已存在：" + roleCode);
        }
        Role role = new Role("role-" + UUID.randomUUID(), roleCode, roleName,
                roleSort == null ? 0 : roleSort, RoleStatus.ACTIVE, remark, false);
        return roleRepository.save(role);
    }

    @Transactional
    public Role updateRole(String roleId, String roleName, Integer roleSort, String remark) {
        Role role = getRole(roleId);
        role.update(roleName, roleSort, remark);
        return roleRepository.save(role);
    }

    /** 停用：内置角色不可停用。 */
    @Transactional
    public Role disableRole(String roleId) {
        Role role = getRole(roleId);
        role.disable();
        Role saved = roleRepository.save(role);
        revokeTokensOfRole(roleId);
        return saved;
    }

    @Transactional
    public Role enableRole(String roleId) {
        Role role = getRole(roleId);
        role.enable();
        return roleRepository.save(role);
    }

    @Transactional
    public void deleteRole(String roleId) {
        Role role = getRole(roleId);
        if (role.isBuiltIn()) {
            throw new BizException(409, "内置角色不可删除：" + role.getRoleCode());
        }
        revokeTokensOfRole(roleId);
        roleRepository.deleteById(roleId);
    }

    /**
     * 菜单授权（整体替换）：校验菜单存在 → 聚合内替换（触发事件）→ 撤销 token。
     * 事件由仓储在事务内写 outbox。
     */
    @Transactional
    public Role grantMenus(String roleId, List<String> menuIds) {
        Role role = getRole(roleId);
        List<String> incoming = menuIds == null ? List.of() : menuIds;
        for (String menuId : incoming) {
            Menu menu = menuRepository.findById(menuId)
                    .orElseThrow(() -> new BizException(404, "菜单不存在：" + menuId));
            if (menu.getMenuType() == cn.chenxiky.iam.domain.model.MenuType.BUTTON
                    && menu.getPerms() == null) {
                throw new BizException(400, "按钮节点必须有权限标识：" + menuId);
            }
        }
        role.replaceMenus(incoming);
        Role saved = roleRepository.save(role);
        revokeTokensOfRole(roleId);
        return saved;
    }

    /** 角色菜单树勾选数据（含已选）。 */
    public List<String> roleMenuIds(String roleId) {
        getRole(roleId);
        return roleRepository.findMenuIdsByRoleId(roleId);
    }

    /** 给用户分配角色 / 取消分配。 */
    @Transactional
    public void assignRoleToIdentity(String identityId, String roleId) {
        getRole(roleId);
        cn.chenxiky.iam.domain.model.UserRoleRef ref =
                new cn.chenxiky.iam.domain.model.UserRoleRef(identityId, roleId);
        roleRepository.saveAssignment(ref);
        tokenBlacklist.revokeIdentity(identityId, Duration.ofHours(2));
    }

    @Transactional
    public void revokeRoleFromIdentity(String identityId, String roleId) {
        roleRepository.deleteAssignment(identityId, roleId);
        tokenBlacklist.revokeIdentity(identityId, Duration.ofHours(2));
    }

    public List<Role> rolesOfIdentity(String identityId) {
        return roleRepository.findRolesByIdentityId(identityId);
    }

    public List<String> identitiesOfRole(String roleId) {
        return roleRepository.findIdentityIdsByRoleId(roleId);
    }

    /** 事件驱动的 token 撤销：授权面变化即失效，重新登录拿新权限。 */
    private void revokeTokensOfRole(String roleId) {
        for (String identityId : roleRepository.findIdentityIdsByRoleId(roleId)) {
            tokenBlacklist.revokeIdentity(identityId, Duration.ofHours(2));
        }
    }
}
