package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;
import java.time.LocalDateTime;

@TableName("sc_cxky_shop")
public class ShopEntity {
    @TableId
    private String shopId;
    private String shopCode;
    private String shopName;
    private String platform;
    private String site;
    private String currency;
    private String status;
    private LocalDate authExpires;
    private String remark;
    private LocalDateTime createdAt;

    public ShopEntity() {}

    public String getShopId() { return shopId; }
    public void setShopId(String v) { this.shopId = v; }
    public String getShopCode() { return shopCode; }
    public void setShopCode(String v) { this.shopCode = v; }
    public String getShopName() { return shopName; }
    public void setShopName(String v) { this.shopName = v; }
    public String getPlatform() { return platform; }
    public void setPlatform(String v) { this.platform = v; }
    public String getSite() { return site; }
    public void setSite(String v) { this.site = v; }
    public String getCurrency() { return currency; }
    public void setCurrency(String v) { this.currency = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public LocalDate getAuthExpires() { return authExpires; }
    public void setAuthExpires(LocalDate v) { this.authExpires = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
