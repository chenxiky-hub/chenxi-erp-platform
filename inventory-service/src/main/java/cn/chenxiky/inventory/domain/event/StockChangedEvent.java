package cn.chenxiky.inventory.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 库存已变更事件：计划域 / 履约域 / 财务域订阅。 */
public record StockChangedEvent(
        Meta meta, String itemId, String skuCode, String warehouseId,
        String movementType, int qtyDelta, String refType, String refId,
        int availableAfter, int inboundAfter, int occupiedAfter, int lockedAfter,
        Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
