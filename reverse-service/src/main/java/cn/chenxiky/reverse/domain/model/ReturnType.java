package cn.chenxiky.reverse.domain.model;

/**
 * 逆向类型：
 * - RETURN_REFUND 退货退款（需收货，退金额）
 * - REPLACE 换货（需收货，需补发）
 * - REISSUE 补发（无需收货，直接补发）
 * - CLAIM 索赔（无需收货，直接退款/赔偿）
 */
public enum ReturnType {
    RETURN_REFUND, REPLACE, REISSUE, CLAIM;

    /** 是否需要先收货（买家寄回）。 */
    public boolean needsReceive() {
        return this == RETURN_REFUND || this == REPLACE;
    }

    /** 终态动作类型：退款 or 补发。 */
    public boolean endsWithRefund() {
        return this == RETURN_REFUND || this == CLAIM;
    }
}
