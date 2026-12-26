package cn.chenxiky.order.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.order.domain.model.OrderLine;

import java.time.Instant;
import java.util.List;

/** 订单已创建事件（接入清洗完成后发布）。 */
public record OrderCreatedEvent(
        Meta meta, String orderId, String scOrderNo, String platform, String shopId,
        String currency, List<OrderLine> lines, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
