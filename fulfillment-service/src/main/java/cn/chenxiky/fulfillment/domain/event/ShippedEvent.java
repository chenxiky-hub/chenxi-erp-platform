package cn.chenxiky.fulfillment.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.fulfillment.domain.model.OutboundLine;

import java.time.Instant;
import java.util.List;

/** 已出库事件（带 trackingNo）→ 物流域（面单/轨迹）、财务域（运费）。 */
public record ShippedEvent(
        Meta meta, String outboundId, String outboundNo, String orderId, String scOrderNo,
        String shopId, String platform, String warehouseId, String trackingNo,
        List<OutboundLine> lines, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
