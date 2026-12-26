package cn.chenxiky.fulfillment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_outbound_line")
public class OutboundLineEntity {
    @TableId
    private String lineId;
    private String outboundId;
    private String skuCode;
    private Integer qty;
    private Integer pickedQty;
    private LocalDateTime createdAt;

    public String getLineId() { return lineId; }
    public void setLineId(String v) { this.lineId = v; }
    public String getOutboundId() { return outboundId; }
    public void setOutboundId(String v) { this.outboundId = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public Integer getQty() { return qty; }
    public void setQty(Integer v) { this.qty = v; }
    public Integer getPickedQty() { return pickedQty; }
    public void setPickedQty(Integer v) { this.pickedQty = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
