package cn.chenxiky.finance.domain.model;

/** 对账差异归类（三单核对差异四类）。 */
public enum DiffType {
    /** 账单缺失：订单有、平台账单无 */
    BILL_MISSING,
    /** 订单缺失：账单有、交易域查无此单 */
    ORDER_MISSING,
    /** 金额不符：订单总额 vs 账单总额超出容差 */
    AMOUNT_MISMATCH,
    /** 物流费缺失：对账时物流域无实际运费 */
    FEE_MISSING;

    public String label() {
        return switch (this) {
            case BILL_MISSING -> "平台账单缺失";
            case ORDER_MISSING -> "交易域订单缺失";
            case AMOUNT_MISMATCH -> "订单与账单金额不符";
            case FEE_MISSING -> "物流实际运费缺失";
        };
    }
}
