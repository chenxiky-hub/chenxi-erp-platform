package cn.chenxiky.product.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 商品可刊登事件：刊登（集成层 SMC）可取此商品。 */
public record ProductListableEvent(
        Meta meta, String productId, String pdmGoodsCode, String name, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
