package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.MenuApplicationService;
import cn.chenxiky.iam.domain.model.MenuType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 菜单管理接口：树查询 + 节点 CRUD。
 * 另含登录用户路由数据端点 /api/menus/user（前端动态路由来源）。
 */
@RestController
@RequestMapping("/api/menus")
public class MenuController {

    private final MenuApplicationService menuApp;

    public MenuController(MenuApplicationService menuApp) {
        this.menuApp = menuApp;
    }

    /** 全量菜单树（管理端）。 */
    @GetMapping
    @PreAuthorize("hasAuthority('PERM_system:menu:edit') or hasAuthority('PERM_system:menu:add') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> tree() {
        return R.ok(menuApp.menuTree());
    }

    /** 当前登录用户菜单树（前端动态路由）。身份取自 SecurityContext（JWT principal）。 */
    @GetMapping("/user")
    public R<List<Map<String, Object>>> userTree() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null || "anonymousUser".equals(auth.getPrincipal())) {
            throw new cn.chenxiky.common.web.exception.BizException(401, "未登录");
        }
        String identityId = String.valueOf(auth.getPrincipal());
        return R.ok(menuApp.userMenuTree(identityId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_system:menu:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        cn.chenxiky.iam.domain.model.Menu menu = menuApp.createMenu(
                (String) body.get("parentId"),
                (String) body.get("menuName"),
                MenuType.of((String) body.get("menuType")),
                body.get("orderNum") == null ? null : ((Number) body.get("orderNum")).intValue(),
                (String) body.get("path"),
                (String) body.get("component"),
                (String) body.get("perms"),
                (String) body.get("icon"),
                body.get("visible") == null ? null : Boolean.parseBoolean(body.get("visible").toString()));
        return R.ok(nodeView(menu));
    }

    @PutMapping("/{menuId}")
    @PreAuthorize("hasAuthority('PERM_system:menu:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> update(@PathVariable String menuId,
                                         @RequestBody Map<String, Object> body) {
        cn.chenxiky.iam.domain.model.Menu menu = menuApp.updateMenu(menuId,
                (String) body.get("parentId"),
                (String) body.get("menuName"),
                body.get("orderNum") == null ? null : ((Number) body.get("orderNum")).intValue(),
                (String) body.get("path"),
                (String) body.get("component"),
                (String) body.get("perms"),
                (String) body.get("icon"),
                body.get("visible") == null ? null : Boolean.parseBoolean(body.get("visible").toString()));
        return R.ok(nodeView(menu));
    }

    @DeleteMapping("/{menuId}")
    @PreAuthorize("hasAuthority('PERM_system:menu:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> delete(@PathVariable String menuId) {
        menuApp.deleteMenu(menuId);
        return R.ok(null);
    }

    /** 节点单条视图（扁平字段）。 */
    private Map<String, Object> nodeView(cn.chenxiky.iam.domain.model.Menu m) {
        Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("menuId", m.getMenuId());
        view.put("parentId", m.getParentId());
        view.put("menuName", m.getMenuName());
        view.put("menuType", String.valueOf(m.getMenuType().code()));
        view.put("orderNum", m.getOrderNum());
        view.put("path", m.getPath());
        view.put("component", m.getComponent());
        view.put("perms", m.getPerms());
        view.put("icon", m.getIcon());
        view.put("visible", m.isVisible());
        return view;
    }
}
