package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** PO 全部收货事件：财务域据此挂应付；对账以此为口径。 */
public record PoReceivedEvent(
        Meta meta, String poId, String poNo, String supplierId,
        String receivedAmount, String currency, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
