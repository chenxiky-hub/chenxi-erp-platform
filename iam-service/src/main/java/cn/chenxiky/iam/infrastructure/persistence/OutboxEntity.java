package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Outbox 表 PO：领域事件与业务数据同一事务落库。 */
@TableName("sc_cxky_outbox")
public class OutboxEntity {
    @TableId
    private String eventId;
    private String aggregateId;
    private String payload;
    private LocalDateTime occurredAt;
    private LocalDateTime publishedAt;

    public OutboxEntity() {}

    public OutboxEntity(String eventId, String aggregateId, String payload, Instant occurredAt) {
        this.eventId = eventId;
        this.aggregateId = aggregateId;
        this.payload = payload;
        this.occurredAt = LocalDateTime.ofInstant(occurredAt, ZoneOffset.UTC);
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getAggregateId() { return aggregateId; }
    public void setAggregateId(String aggregateId) { this.aggregateId = aggregateId; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public Instant getOccurredAt() { return occurredAt.toInstant(ZoneOffset.UTC); }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
    public Instant getPublishedAt() { return publishedAt == null ? null : publishedAt.toInstant(ZoneOffset.UTC); }
    public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public void markPublished(Instant now) { this.publishedAt = LocalDateTime.ofInstant(now, ZoneOffset.UTC); }
}
