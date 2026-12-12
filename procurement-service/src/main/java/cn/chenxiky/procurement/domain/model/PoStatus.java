package cn.chenxiky.procurement.domain.model;

/**
 * PO 状态机（对齐领域设计的采购关键流程）：
 *
 * DRAFT      草稿（请购人编辑行项）
 * SUBMITTED  已提交审批
 * APPROVED   审批通过（可下推供应商）
 * ISSUED     已下推（PO 发给供应商）
 * SEALED     已盖章回传（供应商确认，收货前置）
 * PARTIAL    部分收货
 * RECEIVED   全部收货（可进入对账）
 * SETTLED    已对账结算（终态）
 * REJECTED   审批驳回（终态，可另起新单）
 *
 * 流转守卫（领域不变式）：
 * - 审批通过前不可下推（未审批不下单）
 * - 未盖章回传不可收货（供应商未确认的 PO 收货有法律风险）
 * - 超收容差告警：行项收货数 > 下单数 × (1+容差) 时拒绝
 * - 终态（SETTLED / REJECTED）不可再流转
 */
public enum PoStatus {
    DRAFT, SUBMITTED, APPROVED, ISSUED, SEALED, PARTIAL, RECEIVED, SETTLED, REJECTED;

    /** 是否终态。 */
    public boolean isTerminal() {
        return this == SETTLED || this == REJECTED;
    }

    /** 宽松解析（仓储重建用，未知值落 DRAFT 不炸）。 */
    public static PoStatus of(String raw) {
        if (raw == null || raw.isBlank()) return DRAFT;
        try {
            return PoStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DRAFT;
        }
    }
}
