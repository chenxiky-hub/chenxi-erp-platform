package cn.chenxiky.logistics.domain.model;

/**
 * 运单状态机（物流域主权）：
 * CREATED（接单）→ LABELED（出面单）→ IN_TRANSIT（上网运输）→ DELIVERED（签收，终态）
 * EXCEEXPTION 为异常旁路（STALLED/LOST/CUSTOMS_HOLD/RETURNED），恢复后回 IN_TRANSIT。
 */
public enum ShipmentStatus {
    CREATED,
    LABELED,
    IN_TRANSIT,
    DELIVERED,
    EXCEPTION;

    public boolean isTerminal() { return this == DELIVERED; }

    public static ShipmentStatus of(String v) {
        for (ShipmentStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知运单状态：" + v);
    }
}
