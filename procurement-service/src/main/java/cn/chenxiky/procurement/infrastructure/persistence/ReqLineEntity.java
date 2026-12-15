package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;

/** 备货需求行 PO。 */
@TableName("sc_cxky_req_line")
public class ReqLineEntity {
    @TableId
    private String lineId;
    private String requisitionId;
    private String sku;
    private BigDecimal qty;
    private String supplierId;
    private BigDecimal convertedQty;
    private String remark;

    public ReqLineEntity() {}

    public String getLineId() { return lineId; }
    public void setLineId(String v) { this.lineId = v; }
    public String getRequisitionId() { return requisitionId; }
    public void setRequisitionId(String v) { this.requisitionId = v; }
    public String getSku() { return sku; }
    public void setSku(String v) { this.sku = v; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal v) { this.qty = v; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String v) { this.supplierId = v; }
    public BigDecimal getConvertedQty() { return convertedQty; }
    public void setConvertedQty(BigDecimal v) { this.convertedQty = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
}
