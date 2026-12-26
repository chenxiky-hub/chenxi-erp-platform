package cn.chenxiky.planning.domain.model;

/**
 * 备货需求单状态机：DRAFT → SUBMITTED → APPROVED / REJECTED → CONVERTED。
 * CONVERTED = 采购域已下推 PO（采购域回写触发）。
 */
public enum ReplenishStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    REJECTED,
    CONVERTED;

    public boolean isTerminal() { return this == CONVERTED || this == REJECTED; }

    public static ReplenishStatus of(String v) {
        for (ReplenishStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知备货需求状态：" + v);
    }
}
