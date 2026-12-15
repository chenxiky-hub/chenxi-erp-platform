package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_product_outbox")
public class ProductOutboxEntity {
    @TableId
    private String eventId;
    private String aggregateId;
    private String payload;
    private LocalDateTime occurredAt;
    private LocalDateTime publishedAt;

    public ProductOutboxEntity() {}

    public String getEventId() { return eventId; }
    public void setEventId(String v) { this.eventId = v; }
    public String getAggregateId() { return aggregateId; }
    public void setAggregateId(String v) { this.aggregateId = v; }
    public String getPayload() { return payload; }
    public void setPayload(String v) { this.payload = v; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime v) { this.occurredAt = v; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public void setPublishedAt(LocalDateTime v) { this.publishedAt = v; }
}
