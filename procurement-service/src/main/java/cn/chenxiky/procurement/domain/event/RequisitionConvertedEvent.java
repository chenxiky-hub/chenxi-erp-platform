package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 备货需求全部转出事件：需求闭环，PO 进入履约链路。 */
public record RequisitionConvertedEvent(
        Meta meta, String requisitionId, String reqNo, int poCount, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
