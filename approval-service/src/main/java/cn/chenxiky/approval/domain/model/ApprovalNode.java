package cn.chenxiky.approval.domain.model;

import java.time.Instant;

/**
 * 审批节点（审批链一环）：按角色路由处理人。
 * 通过则 nodeIndex 前进；驳回则整单终态。
 */
public class ApprovalNode {

    private final int seq;                // 节点序号（0 起）
    private final String requiredRole;    // 处理角色（manager/director/finance…）
    private String approverId;            // 实际处理人（操作时填）
    private ApprovalAction action;        // 处理动作
    private String comment;               // 意见留痕
    private Instant actedAt;

    public ApprovalNode(int seq, String requiredRole) {
        if (requiredRole == null || requiredRole.isBlank()) {
            throw new IllegalArgumentException("审批节点角色不能为空");
        }
        this.seq = seq;
        this.requiredRole = requiredRole;
    }

    /** 处理（通过/驳回）。 */
    void act(String approverId, ApprovalAction action, String comment, Instant at) {
        if (this.action != null) {
            throw new IllegalStateException("节点已处理，不可重复操作（seq=" + seq + "）");
        }
        if (action != ApprovalAction.APPROVE && action != ApprovalAction.REJECT) {
            throw new IllegalArgumentException("节点动作只支持通过/驳回");
        }
        this.approverId = approverId;
        this.action = action;
        this.comment = comment;
        this.actedAt = at;
    }

    public int getSeq() { return seq; }
    public String getRequiredRole() { return requiredRole; }
    public String getApproverId() { return approverId; }
    public ApprovalAction getAction() { return action; }
    public String getComment() { return comment; }
    public Instant getActedAt() { return actedAt; }
    public boolean isActed() { return action != null; }

    // ===== 仓储重建 =====
    public void loadActed(String approverId, String action, String comment, Instant at) {
        this.approverId = approverId;
        this.action = action == null ? null : ApprovalAction.valueOf(action);
        this.comment = comment;
        this.actedAt = at;
    }
}
