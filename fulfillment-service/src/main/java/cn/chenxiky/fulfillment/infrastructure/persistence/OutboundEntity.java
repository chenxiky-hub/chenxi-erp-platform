package cn.chenxiky.fulfillment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_outbound")
public class OutboundEntity {
    @TableId
    private String outboundId;
    private String outboundNo;
    private String orderId;
    private String scOrderNo;
    private String shopId;
    private String platform;
    private String warehouseId;
    private String status;
    private String trackingNo;
    private LocalDateTime shippedAt;
    private String cancelReason;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getOutboundId() { return outboundId; }
    public void setOutboundId(String v) { this.outboundId = v; }
    public String getOutboundNo() { return outboundNo; }
    public void setOutboundNo(String v) { this.outboundNo = v; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String v) { this.orderId = v; }
    public String getScOrderNo() { return scOrderNo; }
    public void setScOrderNo(String v) { this.scOrderNo = v; }
    public String getShopId() { return shopId; }
    public void setShopId(String v) { this.shopId = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String v) { this.warehouseId = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String v) { this.trackingNo = v; }
    public LocalDateTime getShippedAt() { return shippedAt; }
    public void setShippedAt(LocalDateTime v) { this.shippedAt = v; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String v) { this.cancelReason = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
