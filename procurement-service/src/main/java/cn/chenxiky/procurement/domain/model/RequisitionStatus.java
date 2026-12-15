package cn.chenxiky.procurement.domain.model;

/**
 * 备货需求状态机（对齐上家真实链路）：
 *
 * DRAFT       草稿（计划域推过来或人工创建）
 * SUBMITTED   已提交审批
 * APPROVED    审批通过（生成请购单 PR 的前置）
 * REJECTED    审批驳回（终态，可另起需求）
 * CONVERTED   已转请购单（PR 已生成；终态）
 * CANCELLED   取消（需求作废；终态）
 *
 * 真实链路：备货需求 →【需求审批】→ 请购单 PR →【跟单确认：核对价格供应商】
 * → 下推 PR → 采购订单 PO（按供应商拆单，带确认价格）。
 */
public enum RequisitionStatus {
    DRAFT, SUBMITTED, APPROVED, REJECTED, CONVERTED, CANCELLED;

    public boolean isTerminal() {
        return this == CONVERTED || this == REJECTED || this == CANCELLED;
    }

    /** 宽松解析（仓储重建）。 */
    public static RequisitionStatus of(String raw) {
        if (raw == null || raw.isBlank()) return DRAFT;
        try {
            return RequisitionStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DRAFT;
        }
    }
}
