package cn.chenxiky.order.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.order.domain.model.OrderLine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** 订单已支付事件 → 履约域（占用库存出库）、财务域（收入记账）。 */
public record OrderPaidEvent(
        Meta meta, String orderId, String scOrderNo, String platform, String shopId,
        BigDecimal totalAmount, String currency, List<OrderLine> lines, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
