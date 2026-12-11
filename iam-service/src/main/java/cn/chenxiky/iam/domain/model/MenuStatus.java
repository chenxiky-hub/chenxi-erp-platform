package cn.chenxiky.iam.domain.model;

/** 菜单状态。 */
public enum MenuStatus {
    ACTIVE, DISABLED;

    public static MenuStatus of(String raw) {
        if (raw == null) return ACTIVE;
        try {
            return MenuStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ACTIVE;
        }
    }
}
