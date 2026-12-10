package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.iam.domain.repository.OutboxRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Outbox 领域仓储实现（MyBatis-Plus）：事件与业务数据同事务落库。 */
@Repository
public class OutboxRepositoryImpl implements OutboxRepository {

    private final OutboxMapper mapper;

    public OutboxRepositoryImpl(OutboxMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void append(String aggregateId, DomainEvent event, String payload) {
        mapper.insert(new OutboxEntity(event.eventId(), aggregateId, payload, event.occurredAt()));
    }

    @Override
    public Iterable<OutboxRecord> listPending(Instant now, int limit) {
        return mapper.selectList(Wrappers.<OutboxEntity>lambdaQuery()
                        .isNull(OutboxEntity::getPublishedAt)
                        .le(OutboxEntity::getOccurredAt, LocalDateTime.ofInstant(now, ZoneOffset.UTC))
                        .orderByAsc(OutboxEntity::getOccurredAt)
                        .last("limit " + limit))
                .stream()
                .map(e -> new OutboxRecord(e.getEventId(), e.getAggregateId(), e.getPayload(), e.getOccurredAt()))
                .toList();
    }

    @Override
    public Iterable<OutboxRecord> findAll() {
        return mapper.selectList(Wrappers.<OutboxEntity>lambdaQuery()
                        .orderByAsc(OutboxEntity::getOccurredAt))
                .stream()
                .map(e -> new OutboxRecord(e.getEventId(), e.getAggregateId(), e.getPayload(), e.getOccurredAt()))
                .toList();
    }

    @Override
    public void markPublished(String eventId, Instant now) {
        OutboxEntity e = mapper.selectById(eventId);
        if (e != null) {
            e.markPublished(now);
            mapper.updateById(e);
        }
    }
}
