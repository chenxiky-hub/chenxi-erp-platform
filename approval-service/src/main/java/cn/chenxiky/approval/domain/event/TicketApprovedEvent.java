package cn.chenxiky.approval.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 审批通过事件：业务域消费后推进自身状态机（如 PO SUBMITTED→APPROVED）。 */
public record TicketApprovedEvent(
        Meta meta, String ticketId, String bizType, String bizId, String bizNo,
        String submitterId, int nodeCount, Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
