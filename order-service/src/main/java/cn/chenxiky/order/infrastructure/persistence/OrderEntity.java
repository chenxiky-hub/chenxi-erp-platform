package cn.chenxiky.order.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_order")
public class OrderEntity {
    @TableId
    private String orderId;
    private String scOrderNo;
    private String platformOrderNo;
    private String shopId;
    private String platform;
    private String status;
    private String buyerName;
    private String buyerPhone;
    private String country;
    private String state;
    private String city;
    private String address;
    private String postalCode;
    private String currency;
    private BigDecimal totalAmount;
    private String cleanStatus;
    private String dirtyReason;
    private LocalDateTime paidAt;
    private LocalDateTime cancelledAt;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getOrderId() { return orderId; }
    public void setOrderId(String v) { this.orderId = v; }
    public String getScOrderNo() { return scOrderNo; }
    public void setScOrderNo(String v) { this.scOrderNo = v; }
    public String getPlatformOrderNo() { return platformOrderNo; }
    public void setPlatformOrderNo(String v) { this.platformOrderNo = v; }
    public String getShopId() { return shopId; }
    public void setShopId(String v) { this.shopId = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getBuyerName() { return buyerName; }
    public void setBuyerName(String v) { this.buyerName = v; }
    public String getBuyerPhone() { return buyerPhone; }
    public void setBuyerPhone(String v) { this.buyerPhone = v; }
    public String getCountry() { return country; }
    public void setCountry(String v) { this.country = v; }
    public String getState() { return state; }
    public void setState(String v) { this.state = v; }
    public String getCity() { return city; }
    public void setCity(String v) { this.city = v; }
    public String getAddress() { return address; }
    public void setAddress(String v) { this.address = v; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String v) { this.postalCode = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal v) { this.totalAmount = v; }
    public String getCleanStatus() { return cleanStatus; }
    public void setCleanStatus(String v) { this.cleanStatus = v; }
    public String getDirtyReason() { return dirtyReason; }
    public void setDirtyReason(String v) { this.dirtyReason = v; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime v) { this.paidAt = v; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime v) { this.cancelledAt = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
