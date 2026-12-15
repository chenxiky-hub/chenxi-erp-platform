package cn.chenxiky.procurement.domain.model;

/**
 * 备货需求状态机：
 *
 * DRAFT      草稿（计划域推过来或人工创建）
 * CONFIRMED  已确认（补货计划敲定，待转采购单）
 * CONVERTED  已全部转出（按供应商拆成多个 PO；终态）
 * CANCELLED  取消（需求作废；终态）
 *
 * 电商流程：计划域（销量+水位算法）产出备货需求 → 确认 → 按供应商拆单
 * 转成多个 PO → PO 走下推/盖章/收货链路。这是「采购的源头」，不是凭空建 PO。
 */
public enum RequisitionStatus {
    DRAFT, CONFIRMED, CONVERTED, CANCELLED;

    public boolean isTerminal() {
        return this == CONVERTED || this == CANCELLED;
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
