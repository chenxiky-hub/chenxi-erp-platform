package cn.chenxiky.planning.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_replenish_req")
public class ReplenishEntity {
    @TableId
    private String reqId;
    private String reqNo;
    private String skuCode;
    private String warehouseId;
    private Integer forecastQty;
    private BigDecimal zFactor;
    private Integer suggestedQty;
    private Integer currentAvailable;
    private Integer reorderPoint;
    private BigDecimal otbBudget;
    private BigDecimal unitCost;
    private Boolean otbPassed;
    private String status;
    private Integer totalQty;
    private String approvalTicketId;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getReqId() { return reqId; }
    public void setReqId(String v) { this.reqId = v; }
    public String getReqNo() { return reqNo; }
    public void setReqNo(String v) { this.reqNo = v; }
    public String getSkuCode() { return skuCode; }
    public void setSkuCode(String v) { this.skuCode = v; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String v) { this.warehouseId = v; }
    public Integer getForecastQty() { return forecastQty; }
    public void setForecastQty(Integer v) { this.forecastQty = v; }
    public BigDecimal getZFactor() { return zFactor; }
    public void setZFactor(BigDecimal v) { this.zFactor = v; }
    public Integer getSuggestedQty() { return suggestedQty; }
    public void setSuggestedQty(Integer v) { this.suggestedQty = v; }
    public Integer getCurrentAvailable() { return currentAvailable; }
    public void setCurrentAvailable(Integer v) { this.currentAvailable = v; }
    public Integer getReorderPoint() { return reorderPoint; }
    public void setReorderPoint(Integer v) { this.reorderPoint = v; }
    public BigDecimal getOtbBudget() { return otbBudget; }
    public void setOtbBudget(BigDecimal v) { this.otbBudget = v; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal v) { this.unitCost = v; }
    public Boolean getOtbPassed() { return otbPassed; }
    public void setOtbPassed(Boolean v) { this.otbPassed = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public Integer getTotalQty() { return totalQty; }
    public void setTotalQty(Integer v) { this.totalQty = v; }
    public String getApprovalTicketId() { return approvalTicketId; }
    public void setApprovalTicketId(String v) { this.approvalTicketId = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String v) { this.createdBy = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
