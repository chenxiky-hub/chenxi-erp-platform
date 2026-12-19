package cn.chenxiky.approval.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.approval.domain.event.TicketApprovedEvent;
import cn.chenxiky.approval.domain.event.TicketRejectedEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * ApprovalTicket 审批单聚合根——公共审批流的核心。
 *
 * <p>路由契约：bizType + bizId 定位业务单据（PO/REQ/PAYMENT/AGENT_ACTION），
 * 业务域提交后只认终态事件（approval.approved / approval.rejected）推进自身状态机。
 *
 * <p>聚合不变式：
 * - 审批链非空（金额分档为空链 = 免审，不建单直接通过）
 * - 只有当前节点（nodeIndex）可操作，且操作人需具备节点角色
 * - 任一节点驳回 → 整单 REJECTED（终态）
 * - 全部节点通过 → APPROVED（终态）→ 发布回写事件
 * - 终态锁定不可再操作
 */
public class ApprovalTicket extends AggregateRoot<String> {

    private final String ticketId;
    private final String bizType;          // PO / REQUISITION / PAYMENT / AGENT_ACTION
    private final String bizId;            // 业务单据 ID
    private final String bizNo;            // 业务单号（留痕可读）
    private final BigDecimal amount;       // 审批金额（分档依据）
    private final String currency;
    private final String submitterId;      // 发起人
    private final String summary;          // 摘要（展示用）
    private final List<ApprovalNode> nodes = new ArrayList<>();
    private int nodeIndex = 0;             // 当前待审节点
    private TicketStatus status;

    public ApprovalTicket(String ticketId, String bizType, String bizId, String bizNo,
                          BigDecimal amount, String currency, String submitterId,
                          String summary, List<ApprovalNode> chain) {
        if (bizType == null || bizType.isBlank()) throw new IllegalArgumentException("bizType 不能为空");
        if (bizId == null || bizId.isBlank()) throw new IllegalArgumentException("bizId 不能为空");
        if (chain == null || chain.isEmpty()) {
            throw new IllegalArgumentException("审批链不能为空（免审不应建单）");
        }
        this.ticketId = ticketId;
        this.bizType = bizType;
        this.bizId = bizId;
        this.bizNo = bizNo == null ? "" : bizNo;
        this.amount = amount;
        this.currency = currency == null || currency.isBlank() ? "CNY" : currency;
        this.submitterId = submitterId;
        this.summary = summary;
        this.nodes.addAll(chain);
        this.status = TicketStatus.PENDING;
    }

    @Override
    public String id() { return ticketId; }

    /** 当前待审节点。 */
    public ApprovalNode currentNode() {
        if (status != TicketStatus.PENDING) return null;
        return nodes.get(nodeIndex);
    }

    /**
     * 审批操作（通过/驳回）。
     * 角色校验：操作人须具备当前节点角色（角色集合由应用层从 IAM 查得传入）。
     */
    public void act(String approverId, java.util.Set<String> approverRoles,
                    boolean approve, String comment) {
        if (status != TicketStatus.PENDING) {
            throw new IllegalStateException("审批单已终态：" + status);
        }
        ApprovalNode current = nodes.get(nodeIndex);
        if (approverRoles == null || !approverRoles.contains(current.getRequiredRole())) {
            throw new IllegalStateException(String.format(
                    "当前节点需 %s 角色审批，操作人无该角色", current.getRequiredRole()));
        }
        current.act(approverId, approve ? ApprovalAction.APPROVE : ApprovalAction.REJECT,
                comment, Instant.now());
        if (!approve) {
            this.status = TicketStatus.REJECTED;
            registerEvent(new TicketRejectedEvent(DomainEvent.meta(), ticketId, bizType,
                    bizId, bizNo, submitterId, approverId, comment, Instant.now()));
            return;
        }
        // 通过 → 链上还有下一节点？
        if (nodeIndex + 1 < nodes.size()) {
            nodeIndex++;
            return;
        }
        // 全链通过
        this.status = TicketStatus.APPROVED;
        registerEvent(new TicketApprovedEvent(DomainEvent.meta(), ticketId, bizType,
                bizId, bizNo, submitterId, nodes.size(), Instant.now()));
    }

    /** 撤回（仅发起人、仅 PENDING）。 */
    public void cancel(String operatorId) {
        if (status != TicketStatus.PENDING) {
            throw new IllegalStateException("审批单已终态，不可撤回");
        }
        if (!submitterId.equals(operatorId)) {
            throw new IllegalStateException("只有发起人可撤回");
        }
        this.status = TicketStatus.CANCELLED;
    }

    public String getTicketId() { return ticketId; }
    public String getBizType() { return bizType; }
    public String getBizId() { return bizId; }
    public String getBizNo() { return bizNo; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getSubmitterId() { return submitterId; }
    public String getSummary() { return summary; }
    public List<ApprovalNode> getNodes() { return List.copyOf(nodes); }
    public int getNodeIndex() { return nodeIndex; }
    public TicketStatus getStatus() { return status; }

    // ===== 仓储重建 =====
    public void loadStatus(TicketStatus s) { this.status = s; }
    public void loadNodeIndex(int i) { this.nodeIndex = i; }
    public void loadNodes(List<ApprovalNode> loaded) {
        this.nodes.clear();
        if (loaded != null) this.nodes.addAll(loaded);
    }
}
