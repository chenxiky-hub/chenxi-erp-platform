package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 请购单下推完成事件：PR 闭环，PO 带确认价格进入履约链路。 */
public record PrConvertedEvent(
        Meta meta, String prId, String prNo, String requisitionId, int poCount, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
