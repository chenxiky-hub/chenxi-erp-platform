package cn.chenxiky.procurement.domain.model;

import java.math.BigDecimal;

/**
 * 请购单行：SKU + 数量 + 建议供应商 + 价格（跟单补价）。
 * convertedQty 记录已下推转 PO 的数量。
 */
public class PrLine {

    private final String lineId;
    private final String prId;
    private final String sku;
    private final BigDecimal qty;
    private String supplierId;                 // 建议（跟单可改）供应商
    private BigDecimal unitPrice = BigDecimal.ZERO;   // 跟单确认价格（下推前置必填>0）
    private BigDecimal convertedQty = BigDecimal.ZERO;
    private String remark;

    public PrLine(String lineId, String prId, String sku, BigDecimal qty,
                  String supplierId, String remark) {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (qty == null || qty.signum() <= 0) throw new IllegalArgumentException("数量必须大于 0");
        if (supplierId == null || supplierId.isBlank()) throw new IllegalArgumentException("供应商不能为空");
        this.lineId = lineId;
        this.prId = prId;
        this.sku = sku;
        this.qty = qty;
        this.supplierId = supplierId;
        this.remark = remark;
    }

    /** 跟单补价/改供应商（DRAFT 态）。 */
    void confirmPrice(BigDecimal unitPrice, String supplierId) {
        if (unitPrice == null || unitPrice.signum() <= 0) {
            throw new IllegalArgumentException("单价必须大于 0");
        }
        this.unitPrice = unitPrice;
        if (supplierId != null && !supplierId.isBlank()) {
            this.supplierId = supplierId;
        }
    }

    /** 下推转出推进。 */
    boolean convert(BigDecimal increment) {
        if (increment == null || increment.signum() <= 0) {
            throw new IllegalArgumentException("转出数量必须大于 0");
        }
        if (convertedQty.add(increment).compareTo(qty) > 0) {
            throw new IllegalStateException(String.format(
                    "转出超出请购量：行 %s 累计 %s 超出 %s", lineId, convertedQty.add(increment), qty));
        }
        this.convertedQty = this.convertedQty.add(increment);
        return isComplete();
    }

    boolean isComplete() { return convertedQty.compareTo(qty) >= 0; }

    public BigDecimal amount() { return qty.multiply(unitPrice); }

    public String getLineId() { return lineId; }
    public String getPrId() { return prId; }
    public String getSku() { return sku; }
    public BigDecimal getQty() { return qty; }
    public String getSupplierId() { return supplierId; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getConvertedQty() { return convertedQty; }
    public String getRemark() { return remark; }

    public void loadUnitPrice(BigDecimal v) { this.unitPrice = v == null ? BigDecimal.ZERO : v; }
    public void loadSupplier(String v) { if (v != null && !v.isBlank()) this.supplierId = v; }
    public void loadConvertedQty(BigDecimal v) { this.convertedQty = v == null ? BigDecimal.ZERO : v; }
}
