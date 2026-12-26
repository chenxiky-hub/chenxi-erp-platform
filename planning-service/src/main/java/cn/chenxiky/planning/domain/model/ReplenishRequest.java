package cn.chenxiky.planning.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.planning.domain.event.ReplenishApprovedEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 备货需求单聚合根：计划域核心产出（补货需求事件 → 采购域）。
 *
 * <p>聚合不变式：
 * <ul>
 *   <li>suggestedQty = ceil(forecastQty × z) − 可用水位 + 再订货点（z 值补货公式），恒 ≥ 0</li>
 *   <li>提交前必须通过 OTB 卡控（预算充足才可 SUBMITTED）</li>
 *   <li>APPROVED 才能被采购域下推（CONVERTED 终态）</li>
 *   <li>审批通过时发布 ReplenishApprovedEvent（补货需求事件）</li>
 * </ul>
 */
public class ReplenishRequest extends AggregateRoot<String> {

    private final String reqId;
    private final String reqNo;
    private final String skuCode;
    private final String warehouseId;
    private final int forecastQty;          // 加权销量预测
    private final BigDecimal zFactor;       // z 值安全系数
    private final int suggestedQty;         // z 值补货建议量
    private final int currentAvailable;     // 计算时可用水位快照
    private final int reorderPoint;
    private final BigDecimal otbBudget;     // 本单预算消耗
    private final BigDecimal unitCost;
    private boolean otbPassed;
    private ReplenishStatus status;
    private int totalQty;                   // 审批后最终数量
    private String approvalTicketId;
    private String createdBy;
    private String remark;

    public ReplenishRequest(String reqId, String reqNo, String skuCode, String warehouseId,
                            int forecastQty, BigDecimal zFactor, int currentAvailable,
                            int reorderPoint, BigDecimal unitCost, String createdBy, String remark) {
        if (skuCode == null || skuCode.isBlank()) throw new IllegalArgumentException("SKU 不能为空");
        if (warehouseId == null || warehouseId.isBlank()) throw new IllegalArgumentException("仓库不能为空");
        if (forecastQty < 0) throw new IllegalArgumentException("预测量不能为负");
        if (zFactor == null || zFactor.signum() < 0) throw new IllegalArgumentException("z 值必须 ≥ 0");
        if (unitCost == null || unitCost.signum() <= 0) throw new IllegalArgumentException("单位成本必须大于 0（OTB 卡控依据）");
        this.reqId = reqId;
        this.reqNo = reqNo;
        this.skuCode = skuCode;
        this.warehouseId = warehouseId;
        this.forecastQty = forecastQty;
        this.zFactor = zFactor;
        this.currentAvailable = currentAvailable;
        this.reorderPoint = reorderPoint;
        this.unitCost = unitCost;
        this.createdBy = createdBy;
        this.remark = remark;
        this.status = ReplenishStatus.DRAFT;
        // z 值补货公式：建议量 = ceil(预测 × z) − 可用 + 再订货点（下限 0）
        double target = forecastQty * zFactor.doubleValue();
        int suggest = (int) Math.ceil(target) - currentAvailable + reorderPoint;
        this.suggestedQty = Math.max(0, suggest);
        this.totalQty = this.suggestedQty;
        // 本单预算 = 建议量 × 单位成本
        this.otbBudget = unitCost.multiply(BigDecimal.valueOf(this.suggestedQty))
                .setScale(2, RoundingMode.HALF_UP);
        this.otbPassed = false;
    }

    @Override
    public String id() { return reqId; }

    /** OTB 卡控：预算充足（预算额度 ≥ 已用 + 本单消耗）才可通过。 */
    public boolean checkOtb(BigDecimal budgetAmount, BigDecimal usedAmount) {
        BigDecimal remain = budgetAmount.subtract(usedAmount);
        this.otbPassed = remain.compareTo(otbBudget) >= 0;
        return otbPassed;
    }

    /** 提交审批（需 OTB 已通过）。 */
    public void submit(String ticketId) {
        if (status != ReplenishStatus.DRAFT) {
            throw notAllowed("提交", ReplenishStatus.DRAFT);
        }
        if (!otbPassed) {
            throw new IllegalStateException("OTB 预算卡控未通过，不可提交（本单消耗 " + otbBudget + "）");
        }
        this.approvalTicketId = ticketId;
        this.status = ReplenishStatus.SUBMITTED;
    }

    /** 审批通过：发布补货需求事件 → 采购域。 */
    public void approve() {
        if (status != ReplenishStatus.SUBMITTED) throw notAllowed("审批通过", ReplenishStatus.SUBMITTED);
        this.status = ReplenishStatus.APPROVED;
        registerEvent(new ReplenishApprovedEvent(DomainEvent.meta(), reqId, reqNo,
                skuCode, warehouseId, totalQty, otbBudget, java.time.Instant.now()));
    }

    /** 审批驳回（终态，可重新发起）。 */
    public void reject(String reason) {
        if (status != ReplenishStatus.SUBMITTED) throw notAllowed("驳回", ReplenishStatus.SUBMITTED);
        this.status = ReplenishStatus.REJECTED;
        this.remark = (remark == null ? "" : remark) + " [驳回：" + reason + "]";
    }

    /** 调整审批数量（审批人可改建议量）。 */
    public void adjustTotalQty(int qty) {
        if (status != ReplenishStatus.SUBMITTED && status != ReplenishStatus.DRAFT) {
            throw notAllowed("调整数量", status);
        }
        if (qty < 0) throw new IllegalArgumentException("数量不能为负");
        this.totalQty = qty;
    }

    /** 采购域下推 PO 完成回写（终态）。 */
    public void markConverted(String poNo) {
        if (status != ReplenishStatus.APPROVED) throw notAllowed("下推", ReplenishStatus.APPROVED);
        this.status = ReplenishStatus.CONVERTED;
        this.remark = (remark == null ? "" : remark) + " [已下推 " + poNo + "]";
    }

    private IllegalStateException notAllowed(String action, ReplenishStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }

    // ===== getters =====
    public String getReqId() { return reqId; }
    public String getReqNo() { return reqNo; }
    public String getSkuCode() { return skuCode; }
    public String getWarehouseId() { return warehouseId; }
    public int getForecastQty() { return forecastQty; }
    public BigDecimal getZFactor() { return zFactor; }
    public int getSuggestedQty() { return suggestedQty; }
    public int getCurrentAvailable() { return currentAvailable; }
    public int getReorderPoint() { return reorderPoint; }
    public BigDecimal getOtbBudget() { return otbBudget; }
    public BigDecimal getUnitCost() { return unitCost; }
    public boolean isOtbPassed() { return otbPassed; }
    public ReplenishStatus getStatus() { return status; }
    public int getTotalQty() { return totalQty; }
    public String getApprovalTicketId() { return approvalTicketId; }
    public String getCreatedBy() { return createdBy; }
    public String getRemark() { return remark; }

    // ===== 仓储重建 =====
    public void loadStatus(ReplenishStatus s) { this.status = s; }
    public void loadOtbPassed(boolean p) { this.otbPassed = p; }
    public void loadTotalQty(int q) { this.totalQty = q; }
    public void loadTicketId(String t) { this.approvalTicketId = t; }
    public void loadRemark(String r) { if (r != null) this.remark = r; }
}
