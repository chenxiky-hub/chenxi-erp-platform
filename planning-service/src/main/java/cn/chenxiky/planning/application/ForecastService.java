package cn.chenxiky.planning.application;

import cn.chenxiky.planning.infrastructure.persistence.ForecastParamEntity;
import cn.chenxiky.planning.infrastructure.persistence.ForecastParamMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 需求预测服务：7/14/30/60/90 天加权销量 × 8 个月系数。
 * 算法主权从 BI 迁入计划域（设计方案：算法在 BI 不在 IFS，重构时先迁主权）。
 *
 * <p>公式：forecastQty = Σ(近 N 天销量 × WEIGHT_ND)，权重可配置（页面可调，即时生效）。
 */
@Service
public class ForecastService {

    private final ForecastParamMapper paramMapper;

    public ForecastService(ForecastParamMapper paramMapper) {
        this.paramMapper = paramMapper;
    }

    /** 权重键与对应天数。 */
    private static final String[] WEIGHT_KEYS = {
            "WEIGHT_7D", "WEIGHT_14D", "WEIGHT_30D", "WEIGHT_60D", "WEIGHT_90D"};

    /**
     * 加权销量预测。
     *
     * @param salesByWindow 各窗口销量（key: 7/14/30/60/90，value: 该窗口总销量）
     * @return 预测需求量（日均加权 × 30 天标准周期，四舍五入）
     */
    public int forecast(Map<String, Integer> salesByWindow) {
        BigDecimal weighted = BigDecimal.ZERO;
        for (String key : WEIGHT_KEYS) {
            Integer sales = salesByWindow.get(key.substring("WEIGHT_".length(), key.length() - 1));
            if (sales == null) continue;
            BigDecimal weight = paramOf(key);
            // 窗口销量 → 日均 → 加权
            int days = Integer.parseInt(key.substring(7, key.length() - 1));
            BigDecimal dailyAvg = BigDecimal.valueOf(sales)
                    .divide(BigDecimal.valueOf(days), 4, RoundingMode.HALF_UP);
            weighted = weighted.add(dailyAvg.multiply(weight));
        }
        // 预测需求 = 加权日均 × 30（一个月标准补货周期）
        return weighted.multiply(BigDecimal.valueOf(30)).setScale(0, RoundingMode.CEILING).intValue();
    }

    /** 读参数（数据库可配，页面改即时生效）。 */
    public BigDecimal paramOf(String key) {
        ForecastParamEntity p = paramMapper.selectOne(Wrappers.<ForecastParamEntity>lambdaQuery()
                .eq(ForecastParamEntity::getParamKey, key));
        if (p != null) return p.getParamValue();
        // 兜底默认
        return switch (key) {
            case "WEIGHT_7D" -> new BigDecimal("0.40");
            case "WEIGHT_14D" -> new BigDecimal("0.25");
            case "WEIGHT_30D" -> new BigDecimal("0.20");
            case "WEIGHT_60D" -> new BigDecimal("0.10");
            case "WEIGHT_90D" -> new BigDecimal("0.05");
            case "Z_DEFAULT" -> new BigDecimal("1.50");
            default -> BigDecimal.ZERO;
        };
    }

    /** 更新参数（页面调权重）。 */
    public void updateParam(String key, BigDecimal value) {
        ForecastParamEntity p = paramMapper.selectOne(Wrappers.<ForecastParamEntity>lambdaQuery()
                .eq(ForecastParamEntity::getParamKey, key));
        if (p == null) {
            p = new ForecastParamEntity();
            p.setParamId("fp-" + key.toLowerCase());
            p.setParamKey(key);
            p.setParamValue(value);
            p.setUpdatedAt(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
            paramMapper.insert(p);
        } else {
            p.setParamValue(value);
            p.setUpdatedAt(java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
            paramMapper.updateById(p);
        }
    }
}
