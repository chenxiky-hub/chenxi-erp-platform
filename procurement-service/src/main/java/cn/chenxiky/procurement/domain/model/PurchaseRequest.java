package cn.chenxiky.procurement.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.PrConvertedEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PurchaseRequest 请购单聚合根（对齐上家链路的中间单据）。
 *
 * <p>链路：备货需求(审批通过) → 生成 PR → 跟单确认（补价/核供应商）
 * → 下推 PR → 按供应商拆 PO（带确认价格）。
 * PR 是采购跟单的工作台——跟单员在此核对供应商报价与供应商信息。
 *
 * 聚合不变式：
 * - 跟单确认（confirmLine/confirm）要求全部行已补价（>0）
 * - 下推生成 PO 只在 CONFIRMED 后
 * - 下推数量不能超过请购量；全部下推 → CONVERTED（终态）
 */
public class PurchaseRequest extends AggregateRoot<String> {

    private final String prId;
    private final String prNo;              // PR-YYYYMMDD-XXXX
    private final String requisitionId;     // 来源需求
    private final String createdBy;         // 跟单员
    private String remark;
    private PrStatus status;
    private final List<PrLine> lines = new ArrayList<>();
    private int createdPoCount = 0;

    public PurchaseRequest(String prId, String prNo, String requisitionId,
                           String createdBy, String remark) {
        if (prNo == null || prNo.isBlank()) throw new IllegalArgumentException("prNo 不能为空");
        this.prId = prId;
        this.prNo = prNo;
        this.requisitionId = requisitionId;
        this.createdBy = createdBy;
        this.remark = remark;
        this.status = PrStatus.DRAFT;
    }

    @Override
    public String id() { return prId; }

    /** 生成 PR 时从需求行带出（DRAFT 态）。 */
    public void addLine(PrLine line) {
        if (status != PrStatus.DRAFT) {
            throw new IllegalStateException("只有待确认 PR 可加行，当前：" + status);
        }
        if (lines.stream().anyMatch(l -> l.getSku().equals(line.getSku()))) {
            throw new IllegalStateException("行项 SKU 重复：" + line.getSku());
        }
        lines.add(line);
    }

    public void loadLines(List<PrLine> loaded) {
        this.lines.clear();
        if (loaded != null) this.lines.addAll(loaded);
    }

    /** 跟单补价/改供应商（按行，DRAFT 态）。 */
    public void confirmLine(String lineId, java.math.BigDecimal unitPrice, String supplierId) {
        if (status != PrStatus.DRAFT) {
            throw new IllegalStateException("只有待确认 PR 可补价，当前：" + status);
        }
        findLine(lineId).confirmPrice(unitPrice, supplierId);
    }

    /**
     * 跟单整体确认（信息无误）：要求全部行已补价（>0）。
     * CONFIRMED 后可下推生成 PO。
     */
    public void confirm() {
        if (status != PrStatus.DRAFT) {
            throw new IllegalStateException("当前状态 " + status + " 不允许「确认」（需 DRAFT）");
        }
        if (lines.isEmpty()) throw new IllegalStateException("空 PR 不可确认");
        boolean allPriced = lines.stream().allMatch(l -> l.getUnitPrice().signum() > 0);
        if (!allPriced) {
            List<String> unpriced = lines.stream()
                    .filter(l -> l.getUnitPrice().signum() <= 0)
                    .map(PrLine::getSku).toList();
            throw new IllegalStateException("以下行未补价不可确认：" + String.join("、", unpriced));
        }
        this.status = PrStatus.CONFIRMED;
    }

    public void cancel() {
        if (status == PrStatus.CONVERTED) {
            throw new IllegalStateException("已下推，不可取消");
        }
        this.status = PrStatus.CANCELLED;
    }

    /** 下推前置：按供应商归组（CONFIRMED 态，未转完的行）。 */
    public Map<String, List<PrLine>> groupBySupplier() {
        if (status != PrStatus.CONFIRMED) {
            throw new IllegalStateException("只有跟单确认后的 PR 可下推，当前：" + status);
        }
        Map<String, List<PrLine>> groups = new LinkedHashMap<>();
        for (PrLine line : lines) {
            if (!line.isComplete()) {
                groups.computeIfAbsent(line.getSupplierId(), k -> new ArrayList<>()).add(line);
            }
        }
        return groups;
    }

    /** PO 生成成功后回调消耗。返回是否全部下推完。 */
    public boolean markConverted(String lineId, java.math.BigDecimal qty) {
        if (status != PrStatus.CONFIRMED) {
            throw new IllegalStateException("当前状态 " + status + " 不可下推转出");
        }
        findLine(lineId).convert(qty);
        boolean allDone = lines.stream().allMatch(PrLine::isComplete);
        if (allDone) {
            this.status = PrStatus.CONVERTED;
            registerEvent(new PrConvertedEvent(DomainEvent.meta(), prId, prNo,
                    requisitionId, createdPoCount, java.time.Instant.now()));
        }
        return allDone;
    }

    public void recordPoCreated() { this.createdPoCount++; }

    private PrLine findLine(String lineId) {
        return lines.stream()
                .filter(l -> l.getLineId().equals(lineId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("PR 行不存在：" + lineId));
    }

    public String getPrId() { return prId; }
    public String getPrNo() { return prNo; }
    public String getRequisitionId() { return requisitionId; }
    public String getCreatedBy() { return createdBy; }
    public String getRemark() { return remark; }
    public PrStatus getStatus() { return status; }
    public List<PrLine> getLines() { return List.copyOf(lines); }

    public void loadStatus(PrStatus s) { this.status = s; }
    public void loadRemark(String v) { this.remark = v; }
    public void loadPoCount(int c) { this.createdPoCount = c; }
}
