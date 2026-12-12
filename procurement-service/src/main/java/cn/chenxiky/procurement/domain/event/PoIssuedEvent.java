package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** PO 已下推事件：库存域据此登记在途库存；Agent 催交以此为起点。 */
public record PoIssuedEvent(
        Meta meta, String poId, String poNo, String supplierId,
        String totalAmount, String currency, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
