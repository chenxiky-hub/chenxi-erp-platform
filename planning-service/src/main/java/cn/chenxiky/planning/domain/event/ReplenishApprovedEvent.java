package cn.chenxiky.planning.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/** 补货需求事件：备货需求单审批通过后发布 → 采购域下推 PO。 */
public record ReplenishApprovedEvent(
        Meta meta, String reqId, String reqNo, String skuCode, String warehouseId,
        int totalQty, BigDecimal estimatedCost, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
