package cn.chenxiky.procurement.domain.model;

import java.math.BigDecimal;

/**
 * 备货需求行：SKU + 建议采购数量 + 建议供应商（电商按供应商拆单的依据）。
 * convertedQty 记录已转出数量（分批转出用），全部转出 = 行完结。
 */
public class ReqLine {

    private final String lineId;
    private final String requisitionId;
    private final String sku;
    private final BigDecimal qty;           // 建议采购数量
    private final String supplierId;        // 建议供应商
    private BigDecimal convertedQty = BigDecimal.ZERO;  // 已转出数量
    private String remark;

    public ReqLine(String lineId, String requisitionId, String sku,
                   BigDecimal qty, String supplierId, String remark) {
        if (sku == null || sku.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (qty == null || qty.signum() <= 0) throw new IllegalArgumentException("需求数量必须大于 0");
        if (supplierId == null || supplierId.isBlank()) {
            throw new IllegalArgumentException("建议供应商不能为空（电商按供应商拆单的前提）");
        }
        this.lineId = lineId;
        this.requisitionId = requisitionId;
        this.sku = sku;
        this.qty = qty;
        this.supplierId = supplierId;
        this.remark = remark;
    }

    /** 转出推进（转 PO 时按供应商归组消耗）。返回本行是否转完。 */
    boolean convert(BigDecimal increment) {
        if (increment == null || increment.signum() <= 0) {
            throw new IllegalArgumentException("转出数量必须大于 0");
        }
        if (convertedQty.add(increment).compareTo(qty) > 0) {
            throw new IllegalStateException(String.format(
                    "转出超出需求：行 %s 累计 %s 超出 %s", lineId, convertedQty.add(increment), qty));
        }
        this.convertedQty = this.convertedQty.add(increment);
        return isComplete();
    }

    boolean isComplete() {
        return convertedQty.compareTo(qty) >= 0;
    }

    public String getLineId() { return lineId; }
    public String getRequisitionId() { return requisitionId; }
    public String getSku() { return sku; }
    public BigDecimal getQty() { return qty; }
    public String getSupplierId() { return supplierId; }
    public BigDecimal getConvertedQty() { return convertedQty; }
    public String getRemark() { return remark; }

    public void loadConvertedQty(BigDecimal v) {
        this.convertedQty = v == null ? BigDecimal.ZERO : v;
    }
}
