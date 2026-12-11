package cn.chenxiky.iam.domain.model;

/** 字典状态。 */
public enum DictStatus {
    ACTIVE, DISABLED;

    public static DictStatus of(String raw) {
        if (raw == null) return ACTIVE;
        try {
            return DictStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return ACTIVE;
        }
    }
}
