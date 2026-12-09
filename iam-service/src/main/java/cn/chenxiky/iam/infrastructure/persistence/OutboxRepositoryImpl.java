package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.iam.domain.repository.OutboxRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;

/** Outbox 领域仓储实现：把领域事件写成 outbox 记录，与业务数据同事务。 */
@Repository
public class OutboxRepositoryImpl implements OutboxRepository {

    private final OutboxJpaRepository jpa;

    public OutboxRepositoryImpl(OutboxJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public void append(String aggregateId, DomainEvent event, String payload) {
        jpa.save(new OutboxEntity(event.eventId(), aggregateId, payload, event.occurredAt()));
    }

    @Override
    public Iterable<OutboxRecord> listPending(Instant now, int limit) {
        return jpa.findPending(now).stream()
                .limit(limit)
                .map(e -> new OutboxRecord(e.getEventId(), e.getAggregateId(), e.getPayload(), e.getOccurredAt()))
                .toList();
    }

    @Override
    public Iterable<OutboxRecord> findAll() {
        return jpa.findAll().stream()
                .map(e -> new OutboxRecord(e.getEventId(), e.getAggregateId(), e.getPayload(), e.getOccurredAt()))
                .toList();
    }

    @Override
    public void markPublished(String eventId, Instant now) {
        jpa.findById(eventId).ifPresent(e -> e.markPublished(now));
    }
}
