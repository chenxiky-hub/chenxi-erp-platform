package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.common.ddd.DomainEvent;
import java.time.Instant;

/**
 * Outbox 仓储：领域事件和业务数据在同一本地事务落库，投递器随后异步发出。
 * 对应方案里的 outbox + 幂等 + 对账一致性策略。
 */
public interface OutboxRepository {

    void append(String aggregateId, DomainEvent event, String payload);

    /** 列出未投递事件，投递器重试用。 */
    Iterable<OutboxRecord> listPending(Instant now, int limit);

    /** 只读查询：控制台事件列表，含已投递事件。 */
    Iterable<OutboxRecord> findAll();

    void markPublished(String eventId, Instant now);

    record OutboxRecord(String eventId, String aggregateId, String payload, Instant occurredAt) {
    }
}
