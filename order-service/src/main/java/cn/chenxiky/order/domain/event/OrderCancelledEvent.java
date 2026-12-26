package cn.chenxiky.order.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.order.domain.model.OrderLine;

import java.time.Instant;
import java.util.List;

/** 订单已取消事件 → 履约域（释放占用）、财务域（冲销）。 */
public record OrderCancelledEvent(
        Meta meta, String orderId, String scOrderNo, String platform, String shopId,
        String reason, List<OrderLine> lines, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
