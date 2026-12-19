package cn.chenxiky.approval.domain.model;

/**
 * 审批单状态机：
 *
 * PENDING   待审批（当前节点等待处理人操作）
 * APPROVED  全部节点通过（终态）→ 事件回写业务域
 * REJECTED  任一节点驳回（终态）→ 事件回写业务域
 * CANCELLED 发起方撤回（终态）
 *
 * 多级链：PENDING 态逐节点推进（nodeIndex），任一节点驳回即终态。
 */
public enum TicketStatus {
    PENDING, APPROVED, REJECTED, CANCELLED;

    public boolean isTerminal() {
        return this != PENDING;
    }

    public static TicketStatus of(String raw) {
        if (raw == null || raw.isBlank()) return PENDING;
        try {
            return TicketStatus.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return PENDING;
        }
    }
}
