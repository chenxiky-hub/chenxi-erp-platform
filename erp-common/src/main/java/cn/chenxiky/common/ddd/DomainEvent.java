package cn.chenxiky.common.ddd;

import java.time.Instant;
import java.util.UUID;

/**
 * 领域事件标记接口。
 * 所有跨聚合 / 跨域的事件都实现它，outbox 表只存这个接口的序列化结果。
 */
public interface DomainEvent {

    String eventId();

    Instant occurredAt();

    /** 默认工厂：生成事件 ID 与发生时间，避免每个事件重复写。 */
    static Meta meta() {
        return new Meta(UUID.randomUUID().toString(), Instant.now());
    }

    record Meta(String eventId, Instant occurredAt) {
    }
}
