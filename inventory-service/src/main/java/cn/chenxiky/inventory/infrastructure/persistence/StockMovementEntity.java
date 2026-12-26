package cn.chenxiky.inventory.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("sc_cxky_stock_movement")
public class StockMovementEntity {
    @TableId
    private String movementId;
    private String itemId;
    private String skuCode;
    private String warehouseId;
    private String movementType;
    private Integer qtyDelta;
    private String refType;
    private String refId;
    private String idempotencyKey;
    private String operator;
    private String remark;
    private LocalDateTime createdAt;

    public String getMovementId() { return movementId; }
    public void setMovementId(String v) { this.movementId = v; }
    public String getItemId() { return itemId; }
    public void setItemId(String v) { this.itemId = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String v) { this.warehouseId = v; }
    public String getMovementType() { return movementType; }
    public void setMovementType(String v) { this.movementType = v; }
    public Integer getQtyDelta() { return qtyDelta; }
    public void setQtyDelta(Integer v) { this.qtyDelta = v; }
    public String getRefType() { return refType; }
    public void setRefType(String v) { this.refType = v; }
    public String getRefId() { return refId; }
    public void setRefId(String v) { this.refId = v; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String v) { this.idempotencyKey = v; }
    public String getOperator() { return operator; }
    public void setOperator(String v) { this.operator = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
