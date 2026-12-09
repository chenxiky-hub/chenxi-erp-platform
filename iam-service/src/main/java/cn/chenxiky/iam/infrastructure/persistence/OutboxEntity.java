package cn.chenxiky.iam.infrastructure.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Outbox 表实体：领域事件与业务数据同一事务落库。 */
@Entity
@Table(name = "sc_cxky_outbox")
public class OutboxEntity {
    @Id
    private String eventId;
    private String aggregateId;
    private String payload;
    private Instant occurredAt;
    private Instant publishedAt;

    protected OutboxEntity() {}

    public OutboxEntity(String eventId, String aggregateId, String payload, Instant occurredAt) {
        this.eventId = eventId;
        this.aggregateId = aggregateId;
        this.payload = payload;
        this.occurredAt = occurredAt;
    }

    public String getEventId() { return eventId; }
    public String getAggregateId() { return aggregateId; }
    public String getPayload() { return payload; }
    public Instant getOccurredAt() { return occurredAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public void markPublished(Instant now) { this.publishedAt = now; }
}
