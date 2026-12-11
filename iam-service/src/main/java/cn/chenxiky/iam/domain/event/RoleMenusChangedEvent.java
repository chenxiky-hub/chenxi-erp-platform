package cn.chenxiky.iam.domain.event;

import cn.chenxiky.common.ddd.DomainEvent;

import java.time.Instant;

/**
 * 角色菜单授权变更事件：授权面变化时撤销该角色下所有用户的旧 token，
 * 重新登录后拿到新的权限集合。
 */
public record RoleMenusChangedEvent(
        Meta meta,
        String roleId,
        String roleCode,
        Instant occurredAt
) implements DomainEvent {
    @Override public String eventId() { return meta.eventId(); }
    @Override public Instant occurredAt() { return meta.occurredAt(); }
}
