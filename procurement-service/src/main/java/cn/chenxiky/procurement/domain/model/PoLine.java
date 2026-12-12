package cn.chenxiky.procurement.domain.model;

import java.math.BigDecimal;

/**
 * PO 行项（聚合内实体）：
 * SKU 采购数量 / 单价；收到数量（receivedQty）随收货推进，全部到齐 = 行项完结。
 * 不变量：qty > 0；单价非负；receivedQty ∈ [0, qty × (1 + overRatio)]。
 */
public class PoLine {

    private final String lineId;
    private final String poId;
    private final String sku;
    private final BigDecimal qty;
    private final BigDecimal unitPrice;
    private BigDecimal receivedQty = BigDecimal.ZERO;
    private String remark;

    public PoLine(String lineId, String poId, String sku, BigDecimal qty,
                  BigDecimal unitPrice, String remark) {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (qty == null || qty.signum() <= 0) throw new IllegalArgumentException("采购数量必须大于 0");
        if (unitPrice == null || unitPrice.signum() < 0) throw new IllegalArgumentException("单价不能为负");
        this.lineId = lineId;
        this.poId = poId;
        this.sku = sku;
        this.qty = qty;
        this.unitPrice = unitPrice;
        this.remark = remark;
    }

    /**
     * 收货推进：返回本行是否收齐。
     * 超收校验由聚合根做（需要统一容差口径）。
     */
    boolean receive(BigDecimal increment) {
        if (increment == null || increment.signum() <= 0) {
            throw new IllegalArgumentException("收货数量必须大于 0");
        }
        this.receivedQty = this.receivedQty.add(increment);
        return isComplete();
    }

    /** 行项收齐判断（允许容差内超额收货即视为收齐）。 */
    boolean isComplete() {
        return receivedQty.compareTo(qty) >= 0;
    }

    /** 行金额。 */
    public BigDecimal amount() {
        return qty.multiply(unitPrice);
    }

    public String getLineId() { return lineId; }
    public String getPoId() { return poId; }
    public String getSku() { return sku; }
    public BigDecimal getQty() { return qty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public String getRemark() { return remark; }

    /** 仓储重建用。 */
    public void loadReceivedQty(BigDecimal received) {
        this.receivedQty = received == null ? BigDecimal.ZERO : received;
    }
}
