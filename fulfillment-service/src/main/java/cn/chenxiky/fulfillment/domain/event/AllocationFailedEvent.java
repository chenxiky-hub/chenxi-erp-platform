package cn.chenxiky.fulfillment.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 占用失败事件（库存不足）→ 上游人工介入 / Agent 提示补货。 */
public record AllocationFailedEvent(
        Meta meta, String outboundId, String outboundNo, String orderId, String scOrderNo,
        String reason, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
