package cn.chenxiky.planning.infrastructure.persistence;

import cn.chenxiky.common.events.CrossDomainEventDispatcher;
import cn.chenxiky.common.events.CrossDomainEventDispatcher.OutboxRecord;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 计划域 outbox 端口（投递器用）。 */
@Component
public class PlanningOutboxPort implements CrossDomainEventDispatcher.OutboxPort {

    private final PlanningOutboxMapper mapper;

    public PlanningOutboxPort(PlanningOutboxMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<OutboxRecord> listPending(Instant now, int limit) {
        return mapper.selectList(Wrappers.<PlanningOutboxEntity>lambdaQuery()
                        .isNull(PlanningOutboxEntity::getPublishedAt)
                        .orderByAsc(PlanningOutboxEntity::getOccurredAt)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream().<OutboxRecord>map(r -> new Record(r)).toList();
    }

    @Override
    public int markPublished(String eventId, Instant now) {
        PlanningOutboxEntity e = mapper.selectById(eventId);
        if (e == null) return 0;
        e.setPublishedAt(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        return mapper.updateById(e) > 0 ? 1 : 0;
    }

    record Record(PlanningOutboxEntity entity) implements OutboxRecord {
        @Override public String eventId() { return entity.getEventId(); }
        @Override public String aggregateId() { return entity.getAggregateId(); }
        @Override public String payload() { return entity.getPayload(); }
        @Override public Instant occurredAt() {
            return entity.getOccurredAt() == null ? null : entity.getOccurredAt().toInstant(ZoneOffset.UTC);
        }
    }
}
