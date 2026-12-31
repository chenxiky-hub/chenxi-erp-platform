package cn.chenxiky.finance.domain.model;

/** 付款单状态机：DRAFT→SUBMITTED→APPROVED→PAID / REJECTED。 */
public enum PaymentStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    PAID,
    REJECTED;

    public boolean isTerminal() { return this == PAID || this == REJECTED; }

    public static PaymentStatus of(String v) {
        for (PaymentStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知付款状态：" + v);
    }
}
