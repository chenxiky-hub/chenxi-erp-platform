package cn.chenxiky.iam.domain.model;

/** 菜单类型：M 目录 / C 菜单 / F 按钮（按钮即权限节点）。 */
public enum MenuType {
    DIR('M'), MENU('C'), BUTTON('F');

    private final char code;

    MenuType(char code) { this.code = code; }

    public char code() { return code; }

    public static MenuType of(char code) {
        for (MenuType t : values()) {
            if (t.code == code) return t;
        }
        throw new IllegalArgumentException("未知菜单类型：" + code);
    }

    public static MenuType of(String raw) {
        if (raw == null || raw.isBlank()) return MENU;
        String v = raw.trim().toUpperCase();
        for (MenuType t : values()) {
            if (t.name().startsWith(v) || String.valueOf(t.code).equalsIgnoreCase(v)) return t;
        }
        return MENU;
    }
}
