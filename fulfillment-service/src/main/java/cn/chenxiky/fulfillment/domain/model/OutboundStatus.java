package cn.chenxiky.fulfillment.domain.model;

/**
 * 出库单状态机：
 * CREATED（建单）→ ALLOCATED（库存已占用）→ PICKING（拣货中）→ PICKED（拣完）
 * → SHIPPED（标发出库，带 trackingNo，终态）；
 * SHIPPED 前（含 ALLOCATED/PICKING/PICKED）可 CANCELLED（释放占用）。
 */
public enum OutboundStatus {
    CREATED,
    ALLOCATED,
    PICKING,
    PICKED,
    SHIPPED,
    CANCELLED;

    public boolean isTerminal() { return this == SHIPPED || this == CANCELLED; }

    public static OutboundStatus of(String v) {
        for (OutboundStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知出库单状态：" + v);
    }
}
