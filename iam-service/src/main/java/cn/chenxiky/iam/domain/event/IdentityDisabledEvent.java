package cn.chenxiky.iam.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/** 离职 / 停用事件：驱动会话失效、权限回收、业务交接。 */
public record IdentityDisabledEvent(
        Meta meta,
        String identityId,
        Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
}
