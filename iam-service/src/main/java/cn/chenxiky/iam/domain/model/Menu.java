package cn.chenxiky.iam.domain.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu 聚合根：菜单树节点，同时承载按钮权限（menuType=F 时 perms 是核心）。
 *
 * <p>口径（与 suncent 老系统一致）：
 * <ul>
 *   <li>M 目录 / C 菜单 / F 按钮 三类节点同表存储，parent_id 组树</li>
 *   <li>F 节点不参与路由渲染，只做 v-permission 权限标识</li>
 *   <li>perms 格式「域:资源:操作」，如 system:user:add</li>
 * </ul>
 *
 * <p>不变量：删除节点必须无子节点（防止树悬挂）；有子节点的只能先处理子节点。
 */
public class Menu {

    private final String menuId;
    private String parentId;
    private String menuName;
    private MenuType menuType;
    private int orderNum;
    private String path;
    private String component;
    private String perms;
    private String icon;
    private boolean visible;
    private MenuStatus status;

    public Menu(String menuId, String parentId, String menuName, MenuType menuType,
                int orderNum, String path, String component, String perms,
                String icon, boolean visible, MenuStatus status) {
        if (menuName == null || menuName.isBlank()) throw new IllegalArgumentException("menuName 不能为空");
        if (menuType == null) throw new IllegalArgumentException("menuType 不能为空");
        this.menuId = menuId;
        this.parentId = parentId == null || parentId.isBlank() ? "0" : parentId;
        this.menuName = menuName;
        this.menuType = menuType;
        this.orderNum = orderNum;
        this.path = path;
        this.component = component;
        this.perms = perms;
        this.icon = icon;
        this.visible = visible;
        this.status = status == null ? MenuStatus.ACTIVE : status;
    }

    public String getMenuId() { return menuId; }
    public String getParentId() { return parentId; }
    public String getMenuName() { return menuName; }
    public MenuType getMenuType() { return menuType; }
    public int getOrderNum() { return orderNum; }
    public String getPath() { return path; }
    public String getComponent() { return component; }
    public String getPerms() { return perms; }
    public String getIcon() { return icon; }
    public boolean isVisible() { return visible; }
    public MenuStatus getStatus() { return status; }

    public void update(String parentId, String menuName, Integer orderNum,
                       String path, String component, String perms, String icon,
                       Boolean visible) {
        if (parentId != null) this.parentId = parentId.isBlank() ? "0" : parentId;
        if (menuName != null && !menuName.isBlank()) this.menuName = menuName;
        if (orderNum != null) this.orderNum = orderNum;
        if (path != null) this.path = path;
        if (component != null) this.component = component;
        if (perms != null) this.perms = perms;
        if (icon != null) this.icon = icon;
        if (visible != null) this.visible = visible;
    }

    public void disable() { this.status = MenuStatus.DISABLED; }
    public void enable() { this.status = MenuStatus.ACTIVE; }

    /** 树节点视图（查询侧组装用，聚合本身不持有子节点引用）。 */
    public static class TreeNode {
        private final Menu menu;
        private final List<TreeNode> children = new ArrayList<>();

        public TreeNode(Menu menu) { this.menu = menu; }
        public Menu getMenu() { return menu; }
        public List<TreeNode> getChildren() { return children; }
    }
}
