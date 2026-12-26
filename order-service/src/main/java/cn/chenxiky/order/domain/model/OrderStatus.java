package cn.chenxiky.order.domain.model;

/**
 * 订单状态机（交易域主权）：
 * CREATED → PAID → (CANCELLED)
 * PAID 是发布"订单已支付"事件的态——履约域从这里接手占用库存。
 * 不做发货（履约域）、不算钱（财务域）——方案红线。
 */
public enum OrderStatus {
    /** 已创建（接入清洗完成） */
    CREATED,
    /** 已支付（可履约） */
    PAID,
    /** 已取消（终态） */
    CANCELLED;

    public boolean isTerminal() { return this == CANCELLED; }

    public static OrderStatus of(String v) {
        for (OrderStatus s : values()) {
            if (s.name().equalsIgnoreCase(v)) return s;
        }
        throw new IllegalArgumentException("未知订单状态：" + v);
    }
}
