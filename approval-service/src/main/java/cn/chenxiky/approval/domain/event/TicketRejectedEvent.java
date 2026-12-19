package cn.chenxiky.approval.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 审批驳回事件：业务域消费后驳回自身状态机。 */
public record TicketRejectedEvent(
        Meta meta, String ticketId, String bizType, String bizId, String bizNo,
        String submitterId, String rejectorId, String reason, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
