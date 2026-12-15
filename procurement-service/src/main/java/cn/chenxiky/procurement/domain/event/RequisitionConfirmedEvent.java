package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 备货需求确认事件。 */
public record RequisitionConfirmedEvent(
        Meta meta, String requisitionId, String reqNo, int lineCount, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
