package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.Menu;
import cn.chenxiky.iam.domain.model.MenuStatus;
import cn.chenxiky.iam.domain.model.MenuType;
import cn.chenxiky.iam.domain.model.RoleStatus;
import cn.chenxiky.iam.domain.repository.MenuRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 菜单仓储实现。 */
@Repository
public class MenuRepositoryImpl implements MenuRepository {

    private final MenuMapper menuMapper;
    private final RoleMenuMapper roleMenuMapper;

    public MenuRepositoryImpl(MenuMapper menuMapper, RoleMenuMapper roleMenuMapper) {
        this.menuMapper = menuMapper;
        this.roleMenuMapper = roleMenuMapper;
    }

    @Override
    public Menu save(Menu menu) {
        MenuEntity row = toEntity(menu);
        if (menuMapper.selectById(menu.getMenuId()) == null) {
            row.setCreatedAt(LocalDateTime.now());
            menuMapper.insert(row);
        } else {
            menuMapper.updateById(row);
        }
        return menu;
    }

    @Override
    public Optional<Menu> findById(String menuId) {
        return Optional.ofNullable(menuMapper.selectById(menuId)).map(this::toDomain);
    }

    @Override
    public List<Menu> findAll() {
        return menuMapper.selectList(Wrappers.<MenuEntity>lambdaQuery()
                        .orderByAsc(MenuEntity::getOrderNum))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<Menu> findByParentId(String parentId) {
        return menuMapper.selectList(Wrappers.<MenuEntity>lambdaQuery()
                        .eq(MenuEntity::getParentId, parentId)
                        .orderByAsc(MenuEntity::getOrderNum))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByPerm(String perms) {
        return menuMapper.selectCount(Wrappers.<MenuEntity>lambdaQuery()
                .eq(MenuEntity::getPerms, perms)) > 0;
    }

    @Override
    public List<Menu> findMenusByIdentityId(String identityId) {
        // 仅启用角色 + 启用菜单参与授权
        List<String> menuIds = roleMenuMapper.selectList(Wrappers.<RoleMenuEntity>lambdaQuery()
                        .inSql(RoleMenuEntity::getRoleId,
                                "SELECT role_id FROM sc_cxky_user_role WHERE identity_id = '" + identityId.replace("'", "''") + "'"
                                        + " AND role_id IN (SELECT role_id FROM sc_cxky_role WHERE status = 'ACTIVE')"))
                .stream().map(RoleMenuEntity::getMenuId).distinct().toList();
        if (menuIds.isEmpty()) return List.of();
        return menuMapper.selectBatchIds(menuIds).stream()
                .filter(m -> "ACTIVE".equals(m.getStatus()))
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<Menu> findMenusByRoleId(String roleId) {
        List<String> menuIds = roleMenuMapper.selectList(Wrappers.<RoleMenuEntity>lambdaQuery()
                        .eq(RoleMenuEntity::getRoleId, roleId))
                .stream().map(RoleMenuEntity::getMenuId).toList();
        if (menuIds.isEmpty()) return List.of();
        return menuMapper.selectBatchIds(menuIds).stream().map(this::toDomain).toList();
    }

    @Override
    public List<String> findMenuIdsByRoleId(String roleId) {
        return roleMenuMapper.selectList(Wrappers.<RoleMenuEntity>lambdaQuery()
                        .eq(RoleMenuEntity::getRoleId, roleId))
                .stream().map(RoleMenuEntity::getMenuId).toList();
    }

    @Override
    public boolean hasChildren(String menuId) {
        return menuMapper.selectCount(Wrappers.<MenuEntity>lambdaQuery()
                .eq(MenuEntity::getParentId, menuId)) > 0;
    }

    @Override
    public void deleteById(String menuId) {
        menuMapper.deleteById(menuId);
    }

    private MenuEntity toEntity(Menu menu) {
        MenuEntity e = new MenuEntity();
        e.setMenuId(menu.getMenuId());
        e.setParentId(menu.getParentId());
        e.setMenuName(menu.getMenuName());
        e.setMenuType(String.valueOf(menu.getMenuType().code()));
        e.setOrderNum(menu.getOrderNum());
        e.setPath(menu.getPath());
        e.setComponent(menu.getComponent());
        e.setPerms(menu.getPerms());
        e.setIcon(menu.getIcon());
        e.setVisible(menu.isVisible());
        e.setStatus(RoleStatus.ACTIVE.name());
        return e;
    }

    private Menu toDomain(MenuEntity e) {
        MenuStatus status = MenuStatus.of(e.getStatus());
        return new Menu(e.getMenuId(), e.getParentId(), e.getMenuName(),
                MenuType.of(e.getMenuType()), e.getOrderNum() == null ? 0 : e.getOrderNum(),
                e.getPath(), e.getComponent(), e.getPerms(), e.getIcon(),
                !Boolean.FALSE.equals(e.getVisible()), status);
    }
}
