package cn.chenxiky.order.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_order_line")
public class OrderLineEntity {
    @TableId
    private String lineId;
    private String orderId;
    private String skuCode;
    private String platformSku;
    private Integer qty;
    private BigDecimal unitPrice;
    private BigDecimal lineAmount;
    private LocalDateTime createdAt;

    public String getLineId() { return lineId; }
    public void setLineId(String v) { this.lineId = v; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String v) { this.orderId = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public String getPlatformSku() { return platformSku; }
    public void setPlatformSku(String v) { this.platformSku = v; }
    public Integer getQty() { return qty; }
    public void setQty(Integer v) { this.qty = v; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal v) { this.unitPrice = v; }
    public BigDecimal getLineAmount() { return lineAmount; }
    public void setLineAmount(BigDecimal v) { this.lineAmount = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
