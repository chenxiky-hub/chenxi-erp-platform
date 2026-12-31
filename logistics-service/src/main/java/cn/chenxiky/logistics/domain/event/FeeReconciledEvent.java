package cn.chenxiky.logistics.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/** 费用已对账事件 → 财务域（运费入账）。 */
public record FeeReconciledEvent(
        Meta meta, String shipmentId, String shipmentNo, String trackingNo,
        BigDecimal actualAmount, BigDecimal reconciledAmount, BigDecimal diff,
        String currency, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
