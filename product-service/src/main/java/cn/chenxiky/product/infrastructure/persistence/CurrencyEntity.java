package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("sc_cxky_currency")
public class CurrencyEntity {
    @TableId
    private String currencyCode;
    private String currencyName;
    private String symbol;
    @TableField("`precision`")   // MySQL 保留字列名转义
    private Integer precision;
    private String status;
    private String remark;

    public CurrencyEntity() {}

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String v) { this.currencyCode = v; }
    public String getCurrencyName() { return currencyName; }
    public void setCurrencyName(String v) { this.currencyName = v; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String v) { this.symbol = v; }
    public Integer getPrecision() { return precision; }
    public void setPrecision(Integer v) { this.precision = v; }
    public String getStatus() { return status; }
    public void setStatus(String v) { this.status = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
}
