package cn.chenxiky.finance.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;

/** 对账完成事件（含差异）→ BI/经营分析。 */
public record ReconciliationDoneEvent(
        Meta meta, String scOrderNo, String platform, int reconStatusCode,
        String diffType, BigDecimal diffAmount, BigDecimal grossProfit,
        String currency, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
