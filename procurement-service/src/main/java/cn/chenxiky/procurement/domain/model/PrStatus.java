package cn.chenxiky.procurement.domain.model;

/**
 * 请购单（PR）状态机（对齐上家「采购跟单确认信息后下推」）：
 *
 * DRAFT       待跟单确认（需求审批通过自动生成；跟单核对价格/供应商）
 * CONFIRMED   跟单已确认（信息无误，可下推生成 PO）
 * CONVERTED   已下推（按供应商拆成 PO；终态）
 * CANCELLED   已取消（终态）
 *
 * 链路位置：备货需求(审批通过) → PR(跟单补价确认) → 下推 → PO。
 * PR 是「跟单确认」的工作台：价格、供应商在此环节核对修正。
 */
public enum PrStatus {
    DRAFT, CONFIRMED, CONVERTED, CANCELLED;

    public boolean isTerminal() {
        return this == CONVERTED || this == CANCELLED;
    }

    public static PrStatus of(String raw) {
        if (raw == null || raw.isBlank()) return DRAFT;
        try {
            return PrStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DRAFT;
        }
    }
}
