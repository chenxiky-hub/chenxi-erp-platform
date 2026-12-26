package cn.chenxiky.order.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 订单行（值对象，随 Order 聚合一起变更）。 */
public class OrderLine {

    private final String lineId;
    private final String orderId;
    private final String skuCode;         // 统一 SKU（清洗时映射）
    private final String platformSku;     // 平台原始 SKU
    private final int qty;
    private final BigDecimal unitPrice;

    public OrderLine(String lineId, String orderId, String skuCode, String platformSku,
                     int qty, BigDecimal unitPrice) {
        if (skuCode == null || skuCode.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (qty <= 0) throw new IllegalArgumentException("数量必须为正：" + qty);
        if (unitPrice == null || unitPrice.signum() < 0) throw new IllegalArgumentException("单价必须 ≥ 0");
        this.lineId = lineId;
        this.orderId = orderId;
        this.skuCode = skuCode;
        this.platformSku = platformSku;
        this.qty = qty;
        this.unitPrice = unitPrice;
    }

    public BigDecimal lineAmount() { return unitPrice.multiply(BigDecimal.valueOf(qty)); }

    public String getLineId() { return lineId; }
    public String getOrderId() { return orderId; }
    public String getSkuCode() { return skuCode; }
    public String getPlatformSku() { return platformSku; }
    public int getQty() { return qty; }
    public BigDecimal getUnitPrice() { return unitPrice; }

    /** 不可变视图。 */
    public List<OrderLine> asList() { return Collections.singletonList(this); }

    static List<OrderLine> copyOf(List<OrderLine> lines) {
        return lines == null ? List.of() : List.copyOf(lines);
    }

    /** 防编译器未使用告警的占位（Instant 用于时间线扩展）。 */
    static Instant unusedPlaceholder() { return Instant.now(); }
}
