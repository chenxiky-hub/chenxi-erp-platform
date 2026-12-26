package cn.chenxiky.fulfillment.domain.model;

/** 出库单行（含拣货回填）。 */
public class OutboundLine {

    private final String lineId;
    private final String outboundId;
    private final String skuCode;
    private final int qty;             // 应拣
    private int pickedQty;             // 实拣（拣货回填）

    public OutboundLine(String lineId, String outboundId, String skuCode, int qty) {
        if (skuCode == null || skuCode.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (qty <= 0) throw new IllegalArgumentException("数量必须为正");
        this.lineId = lineId;
        this.outboundId = outboundId;
        this.skuCode = skuCode;
        this.qty = qty;
    }

    /** 回填实拣数量（≤ 应拣；少拣允许——缺货部分后续处理）。 */
    public void recordPicked(int picked) {
        if (picked <= 0) throw new IllegalArgumentException("实拣数量必须为正");
        if (picked > qty) throw new IllegalArgumentException(
                "实拣 " + picked + " 超过应拣 " + qty);
        this.pickedQty = picked;
    }

    public boolean isPicked() { return pickedQty > 0; }

    public String getLineId() { return lineId; }
    public String getOutboundId() { return outboundId; }
    public String getSkuCode() { return skuCode; }
    public int getQty() { return qty; }
    public int getPickedQty() { return pickedQty; }
}
