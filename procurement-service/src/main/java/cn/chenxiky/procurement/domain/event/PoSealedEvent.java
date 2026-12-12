package cn.chenxiky.procurement.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** PO 已盖章回传事件：收货前置完成，仓库可安排收货计划。 */
public record PoSealedEvent(
        Meta meta, String poId, String poNo, String supplierId, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
