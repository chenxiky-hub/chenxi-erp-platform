package cn.chenxiky.inventory.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 低水位事件：可用 ≤ 再订货点时发布，计划域订阅生成补货需求。 */
public record StockLowEvent(
        Meta meta, String itemId, String skuCode, String warehouseId,
        int available, int reorderPoint, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
