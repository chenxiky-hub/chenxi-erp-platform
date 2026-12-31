package cn.chenxiky.logistics.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 轨迹异常事件 → 财务域、客服（逆向）。 */
public record TrackingExceptionEvent(
        Meta meta, String shipmentId, String shipmentNo, String trackingNo,
        String exceptionCode, String exceptionDesc, String outboundNo, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
