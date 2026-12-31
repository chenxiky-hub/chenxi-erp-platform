package cn.chenxiky.finance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_platform_bill")
public class PlatformBillEntity {
    @TableId
    private String billId;
    private String platform;
    private String scOrderNo;
    private String shopId;
    private BigDecimal grossAmount;
    private BigDecimal commission;
    private BigDecimal adsFee;
    private BigDecimal fbaFee;
    private BigDecimal storageFee;
    private BigDecimal refundAmount;
    private BigDecimal taxFee;
    private BigDecimal netAmount;
    private String currency;
    private String billPeriod;
    private String rawRef;
    private LocalDateTime receivedAt;

    public String getBillId() { return billId; }
    public void setBillId(String v) { this.billId = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getScOrderNo() { return scOrderNo; }
    public void setScOrderNo(String v) { this.scOrderNo = v; }
    public String getShopId() { return shopId; }
    public void setShopId(String v) { this.shopId = v; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal v) { this.grossAmount = v; }
    public BigDecimal getCommission() { return commission; }
    public void setCommission(BigDecimal v) { this.commission = v; }
    public BigDecimal getAdsFee() { return adsFee; }
    public void setAdsFee(BigDecimal v) { this.adsFee = v; }
    public BigDecimal getFbaFee() { return fbaFee; }
    public void setFbaFee(BigDecimal v) { this.fbaFee = v; }
    public BigDecimal getStorageFee() { return storageFee; }
    public void setStorageFee(BigDecimal v) { this.storageFee = v; }
    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal v) { this.refundAmount = v; }
    public BigDecimal getTaxFee() { return taxFee; }
    public void setTaxFee(BigDecimal v) { this.taxFee = v; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal v) { this.netAmount = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public String getBillPeriod() { return billPeriod; }
    public void setBillPeriod(String v) { this.billPeriod = v; }
    public String getRawRef() { return rawRef; }
    public void setRawRef(String v) { this.rawRef = v; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime v) { this.receivedAt = v; }
}
