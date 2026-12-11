package cn.chenxiky.iam.domain.model;

/** 角色状态。 */
public enum RoleStatus {
    ACTIVE, DISABLED;

    public static RoleStatus of(String raw) {
        if (raw == null) return ACTIVE;
        try {
            return RoleStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ACTIVE;
        }
    }

    public String code() { return name(); }
}
