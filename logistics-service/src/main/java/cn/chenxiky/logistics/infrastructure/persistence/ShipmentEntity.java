package cn.chenxiky.logistics.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_shipment")
public class ShipmentEntity {
    @TableId
    private String shipmentId;
    private String shipmentNo;
    private String outboundNo;
    private String trackingNo;
    private String scOrderNo;
    private String warehouseId;
    private String destinationCountry;
    private String carrierCode;
    private String shipMode;
    private String status;
    private String labelUrl;
    private LocalDateTime labeledAt;
    private String lastTrackStatus;
    private String lastTrackDesc;
    private LocalDateTime lastTrackAt;
    private LocalDateTime deliveredAt;
    private String exceptionCode;
    private String exceptionDesc;
    private LocalDateTime exceptionAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getShipmentId() { return shipmentId; }
    public void setShipmentId(String v) { this.shipmentId = v; }
    public String getShipmentNo() { return shipmentNo; }
    public void setShipmentNo(String v) { this.shipmentNo = v; }
    public String getOutboundNo() { return outboundNo; }
    public void setOutboundNo(String v) { this.outboundNo = v; }
    public String getTrackingNo() { return trackingNo; }
    public void setTrackingNo(String v) { this.trackingNo = v; }
    public String getScOrderNo() { return scOrderNo; }
    public void setScOrderNo(String v) { this.scOrderNo = v; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String v) { this.warehouseId = v; }
    public String getDestinationCountry() { return destinationCountry; }
    public void setDestinationCountry(String v) { this.destinationCountry = v; }
    public String getCarrierCode() { return carrierCode; }
    public void setCarrierCode(String v) { this.carrierCode = v; }
    public String getShipMode() { return shipMode; }
    public void setShipMode(String v) { this.shipMode = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getLabelUrl() { return labelUrl; }
    public void setLabelUrl(String v) { this.labelUrl = v; }
    public LocalDateTime getLabeledAt() { return labeledAt; }
    public void setLabeledAt(LocalDateTime v) { this.labeledAt = v; }
    public String getLastTrackStatus() { return lastTrackStatus; }
    public void setLastTrackStatus(String v) { this.lastTrackStatus = v; }
    public String getLastTrackDesc() { return lastTrackDesc; }
    public void setLastTrackDesc(String v) { this.lastTrackDesc = v; }
    public LocalDateTime getLastTrackAt() { return lastTrackAt; }
    public void setLastTrackAt(LocalDateTime v) { this.lastTrackAt = v; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime v) { this.deliveredAt = v; }
    public String getExceptionCode() { return exceptionCode; }
    public void setExceptionCode(String v) { this.exceptionCode = v; }
    public String getExceptionDesc() { return exceptionDesc; }
    public void setExceptionDesc(String v) { this.exceptionDesc = v; }
    public LocalDateTime getExceptionAt() { return exceptionAt; }
    public void setExceptionAt(LocalDateTime v) { this.exceptionAt = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
