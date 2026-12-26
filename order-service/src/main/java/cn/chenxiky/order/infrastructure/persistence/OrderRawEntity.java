package cn.chenxiky.order.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_order_raw")
public class OrderRawEntity {
    @TableId
    private String rawId;
    private String platform;
    private String platformOrderNo;
    private String rawPayload;
    private LocalDateTime receivedAt;
    private Boolean processed;

    public String getRawId() { return rawId; }
    public void setRawId(String v) { this.rawId = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getPlatformOrderNo() { return platformOrderNo; }
    public void setPlatformOrderNo(String v) { this.platformOrderNo = v; }
    public String getRawPayload() { return rawPayload; }
    public void setRawPayload(String v) { this.rawPayload = v; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime v) { this.receivedAt = v; }
    public Boolean getProcessed() { return processed; }
    public void setProcessed(Boolean v) { this.processed = v; }
}
