package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.Menu;
import cn.chenxiky.iam.domain.model.MenuType;
import cn.chenxiky.iam.domain.repository.MenuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 菜单应用服务：菜单树 CRUD + 前端路由数据组装。
 * 树的组装在应用层完成（查询侧），聚合本身只管节点不变量。
 */
@Service
public class MenuApplicationService {

    private final MenuRepository menuRepository;

    public MenuApplicationService(MenuRepository menuRepository) {
        this.menuRepository = menuRepository;
    }

    /** 全量菜单树（管理端）。 */
    public List<Map<String, Object>> menuTree() {
        List<Menu> all = menuRepository.findAll();
        return buildTree(all, "0");
    }

    /** 用户可见菜单树（登录后拉路由）：只含启用角色名下的启用菜单。 */
    public List<Map<String, Object>> userMenuTree(String identityId) {
        List<Menu> menus = menuRepository.findMenusByIdentityId(identityId);
        // 补齐中间目录节点（父节点不在授权列表时也要出现，否则树断裂）
        Map<String, Menu> byId = new LinkedHashMap<>();
        for (Menu m : menus) byId.put(m.getMenuId(), m);
        for (Menu m : menus) {
            String pid = m.getParentId();
            while (!"0".equals(pid) && !byId.containsKey(pid)) {
                Menu parent = menuRepository.findById(pid).orElse(null);
                if (parent == null) break;
                byId.put(pid, parent);
                pid = parent.getParentId();
            }
        }
        return buildTree(new ArrayList<>(byId.values()), "0");
    }

    public Menu getMenu(String menuId) {
        return menuRepository.findById(menuId)
                .orElseThrow(() -> new BizException(404, "菜单不存在"));
    }

    @Transactional
    public Menu createMenu(String parentId, String menuName, MenuType menuType, Integer orderNum,
                           String path, String component, String perms, String icon, Boolean visible) {
        if (menuType == MenuType.BUTTON && (perms == null || perms.isBlank())) {
            throw new BizException(400, "按钮节点必须有权限标识 perms");
        }
        if (!"0".equals(parentId == null ? "0" : parentId)) {
            menuRepository.findById(parentId).orElseThrow(() -> new BizException(404, "父菜单不存在"));
        }
        if (perms != null && !perms.isBlank() && menuRepository.existsByPerm(perms)) {
            throw new BizException(409, "权限标识已被占用：" + perms);
        }
        Menu menu = new Menu("menu-" + UUID.randomUUID(),
                parentId == null || parentId.isBlank() ? "0" : parentId,
                menuName, menuType == null ? MenuType.MENU : menuType,
                orderNum == null ? 0 : orderNum, path, component, perms, icon,
                visible == null || visible, null);
        return menuRepository.save(menu);
    }

    @Transactional
    public Menu updateMenu(String menuId, String parentId, String menuName, Integer orderNum,
                           String path, String component, String perms, String icon, Boolean visible) {
        Menu menu = getMenu(menuId);
        if (menuId.equals(parentId)) {
            throw new BizException(400, "父菜单不能是自己");
        }
        menu.update(parentId, menuName, orderNum, path, component, perms, icon, visible);
        return menuRepository.save(menu);
    }

    @Transactional
    public void deleteMenu(String menuId) {
        Menu menu = getMenu(menuId);
        if (menuRepository.hasChildren(menuId)) {
            throw new BizException(409, "存在子菜单，请先删除子节点");
        }
        menuRepository.deleteById(menuId);
    }

    private List<Map<String, Object>> buildTree(List<Menu> all, String rootParentId) {
        Map<String, List<Menu>> byParent = new LinkedHashMap<>();
        for (Menu m : all) {
            byParent.computeIfAbsent(m.getParentId(), k -> new ArrayList<>()).add(m);
        }
        return buildChildren(byParent, rootParentId);
    }

    private List<Map<String, Object>> buildChildren(Map<String, List<Menu>> byParent, String parentId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Menu m : byParent.getOrDefault(parentId, List.of())) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("menuId", m.getMenuId());
            node.put("parentId", m.getParentId());
            node.put("menuName", m.getMenuName());
            node.put("menuType", String.valueOf(m.getMenuType().code()));
            node.put("orderNum", m.getOrderNum());
            node.put("path", m.getPath());
            node.put("component", m.getComponent());
            node.put("perms", m.getPerms());
            node.put("icon", m.getIcon());
            node.put("visible", m.isVisible());
            node.put("children", buildChildren(byParent, m.getMenuId()));
            result.add(node);
        }
        return result;
    }
}
