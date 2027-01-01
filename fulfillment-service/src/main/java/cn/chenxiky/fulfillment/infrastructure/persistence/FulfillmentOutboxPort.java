package cn.chenxiky.fulfillment.infrastructure.persistence;

import cn.chenxiky.common.events.CrossDomainEventDispatcher;
import cn.chenxiky.common.events.CrossDomainEventDispatcher.OutboxRecord;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 履约域 outbox 端口（投递器用）。 */
@Component
public class FulfillmentOutboxPort implements CrossDomainEventDispatcher.OutboxPort {

    private final FulfillmentOutboxMapper mapper;

    public FulfillmentOutboxPort(FulfillmentOutboxMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<OutboxRecord> listPending(Instant now, int limit) {
        return mapper.selectList(Wrappers.<FulfillmentOutboxEntity>lambdaQuery()
                        .isNull(FulfillmentOutboxEntity::getPublishedAt)
                        .orderByAsc(FulfillmentOutboxEntity::getOccurredAt)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream().<OutboxRecord>map(r -> new Record(r)).toList();
    }

    @Override
    public int markPublished(String eventId, Instant now) {
        FulfillmentOutboxEntity e = mapper.selectById(eventId);
        if (e == null) return 0;
        e.setPublishedAt(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        return mapper.updateById(e) > 0 ? 1 : 0;
    }

    record Record(FulfillmentOutboxEntity entity) implements OutboxRecord {
        @Override public String eventId() { return entity.getEventId(); }
        @Override public String aggregateId() { return entity.getAggregateId(); }
        @Override public String payload() { return entity.getPayload(); }
        @Override public Instant occurredAt() {
            return entity.getOccurredAt() == null ? null : entity.getOccurredAt().toInstant(ZoneOffset.UTC);
        }
    }
}
