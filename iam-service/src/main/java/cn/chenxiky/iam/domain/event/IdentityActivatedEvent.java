package cn.chenxiky.iam.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 准入审批通过事件：由钉钉审批回调 / 采购审批驱动，供审计与对账消费。 */
public record IdentityActivatedEvent(
        Meta meta,
        String identityId,
        String approvalId,
        Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
