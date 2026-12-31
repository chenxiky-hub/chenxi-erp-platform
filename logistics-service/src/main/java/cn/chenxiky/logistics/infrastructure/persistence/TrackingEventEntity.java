package cn.chenxiky.logistics.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_tracking_event")
public class TrackingEventEntity {
    @TableId
    private String eventId;
    private String trackingNo;
    private String nodeStatus;
    private String nodeDesc;
    private String location;
    private LocalDateTime occurredAt;
    private LocalDateTime createdAt;

    public String getEventId() { return eventId; }
    public void setEventId(String v) { this.eventId = v; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String v) { this.trackingNo = v; }
    public String getNodeStatus() { return nodeStatus; }
    public void setNodeStatus(String v) { this.nodeStatus = v; }
    public String getNodeDesc() { return nodeDesc; }
    public void setNodeDesc(String v) { this.nodeDesc = v; }
    public String getLocation() { return location; }
    public void setLocation(String v) { this.location = v; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime v) { this.occurredAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
