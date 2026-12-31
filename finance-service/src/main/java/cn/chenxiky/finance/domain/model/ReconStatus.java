package cn.chenxiky.finance.domain.model;

/** 对账结果（方案口径：1 一致 / 2 不一致）。 */
public enum ReconStatus {
    MATCHED(1),
    MISMATCHED(2);

    private final int code;

    ReconStatus(int code) { this.code = code; }

    public int code() { return code; }

    public static ReconStatus of(int code) {
        for (ReconStatus s : values()) {
            if (s.code == code) return s;
        }
        throw new IllegalArgumentException("未知对账状态：" + code);
    }
}
