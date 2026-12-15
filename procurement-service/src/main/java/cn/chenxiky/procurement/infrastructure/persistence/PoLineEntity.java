package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** PO 行项 PO。 */
@TableName("sc_cxky_po_line")
public class PoLineEntity {
    @TableId
    private String lineId;
    private String poId;
    private String sku;
    private BigDecimal qty;
    private BigDecimal unitPrice;
    private BigDecimal receivedQty;
    private BigDecimal rejectedQty;
    private String remark;

    public PoLineEntity() {}

    public String getLineId() { return lineId; }
    public void setLineId(String lineId) { this.lineId = lineId; }
    public String getPoId() { return poId; }
    public void setPoId(String poId) { this.poId = poId; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal v) { this.rejectedQty = v; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
