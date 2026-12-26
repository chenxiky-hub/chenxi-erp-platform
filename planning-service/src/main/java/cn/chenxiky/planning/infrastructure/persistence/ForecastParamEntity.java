package cn.chenxiky.planning.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("sc_cxky_forecast_param")
public class ForecastParamEntity {
    @TableId
    private String paramId;
    private String paramKey;
    private BigDecimal paramValue;
    private String remark;
    private LocalDateTime updatedAt;

    public String getParamId() { return paramId; }
    public void setParamId(String v) { this.paramId = v; }
    public String getParamKey() { return paramKey; }
    public void setParamKey(String v) { this.paramKey = v; }
    public BigDecimal getParamValue() { return paramValue; }
    public void setParamValue(BigDecimal v) { this.paramValue = v; }
    public String getRemark() { return remark; }
    public void setRemark(String v) { this.remark = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
}
