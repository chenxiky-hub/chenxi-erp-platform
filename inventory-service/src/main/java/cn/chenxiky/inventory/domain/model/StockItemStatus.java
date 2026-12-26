package cn.chenxiky.inventory.domain.model;

/** 库存记录状态。 */
public enum StockItemStatus {
    ACTIVE,
    FROZEN;

    public static StockItemStatus of(String v) {
        for (StockItemStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知库存状态：" + v);
    }
}
