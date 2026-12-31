package cn.chenxiky.finance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_reconciliation")
public class ReconciliationEntity {
    @TableId
    private String reconId;
    private String scOrderNo;
    private String platform;
    private BigDecimal orderAmount;
    private BigDecimal billNet;
    private BigDecimal logisticsFee;
    private String currency;
    private BigDecimal grossProfit;
    private Integer reconStatus;
    private String diffType;
    private BigDecimal diffAmount;
    private String diffDetail;
    private LocalDateTime reconAt;
    private LocalDateTime createdAt;

    public String getReconId() { return reconId; }
    public void setReconId(String v) { this.reconId = v; }
    public String getScOrderNo() { return scOrderNo; }
    public void setScOrderNo(String v) { this.scOrderNo = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public BigDecimal getOrderAmount() { return orderAmount; }
    public void setOrderAmount(BigDecimal v) { this.orderAmount = v; }
    public BigDecimal getBillNet() { return billNet; }
    public void setBillNet(BigDecimal v) { this.billNet = v; }
    public BigDecimal getLogisticsFee() { return logisticsFee; }
    public void setLogisticsFee(BigDecimal v) { this.logisticsFee = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public BigDecimal getGrossProfit() { return grossProfit; }
    public void setGrossProfit(BigDecimal v) { this.grossProfit = v; }
    public Integer getReconStatus() { return reconStatus; }
    public void setReconStatus(Integer v) { this.reconStatus = v; }
    public String getDiffType() { return diffType; }
    public void setDiffType(String v) { this.diffType = v; }
    public BigDecimal getDiffAmount() { return diffAmount; }
    public void setDiffAmount(BigDecimal v) { this.diffAmount = v; }
    public String getDiffDetail() { return diffDetail; }
    public void setDiffDetail(String v) { this.diffDetail = v; }
    public LocalDateTime getReconAt() { return reconAt; }
    public void setReconAt(LocalDateTime v) { this.reconAt = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
