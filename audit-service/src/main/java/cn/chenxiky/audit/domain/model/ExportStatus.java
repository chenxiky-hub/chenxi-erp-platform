package cn.chenxiky.audit.domain.model;

/** 导出单状态机：PENDING→APPROVED→EXECUTED / REJECTED。 */
public enum ExportStatus {
    PENDING,
    APPROVED,
    EXECUTED,
    REJECTED;

    public boolean isTerminal() { return this == EXECUTED || this == REJECTED; }

    public static ExportStatus of(String v) {
        for (ExportStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知导出状态：" + v);
    }
}
