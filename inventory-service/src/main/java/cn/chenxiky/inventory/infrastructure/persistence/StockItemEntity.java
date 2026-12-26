package cn.chenxiky.inventory.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.time.LocalDateTime;

@TableName("sc_cxky_stock_item")
public class StockItemEntity {
    @TableId
    private String itemId;
    private String skuCode;
    private String warehouseId;
    private Integer qtyAvailable;
    private Integer qtyInbound;
    private Integer qtyOccupied;
    private Integer qtyLocked;
    private Integer reorderPoint;
    private String batchNo;
    private String status;
    @Version
    private Long version;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getItemId() { return itemId; }
    public void setItemId(String v) { this.itemId = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String v) { this.warehouseId = v; }
    public Integer getQtyAvailable() { return qtyAvailable; }
    public void setQtyAvailable(Integer v) { this.qtyAvailable = v; }
    public Integer getQtyInbound() { return qtyInbound; }
    public void setQtyInbound(Integer v) { this.qtyInbound = v; }
    public Integer getQtyOccupied() { return qtyOccupied; }
    public void setQtyOccupied(Integer v) { this.qtyOccupied = v; }
    public Integer getQtyLocked() { return qtyLocked; }
    public void setQtyLocked(Integer v) { this.qtyLocked = v; }
    public Integer getReorderPoint() { return reorderPoint; }
    public void setReorderPoint(Integer v) { this.reorderPoint = v; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String v) { this.batchNo = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Long getVersion() { return version; }
    public void setVersion(Long v) { this.version = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
