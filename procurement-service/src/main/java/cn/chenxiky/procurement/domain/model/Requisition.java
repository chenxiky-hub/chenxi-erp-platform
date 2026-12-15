package cn.chenxiky.procurement.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.RequisitionConfirmedEvent;
import cn.chenxiky.procurement.domain.event.RequisitionConvertedEvent;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Requisition 备货需求聚合根：电商采购的源头单据。
 *
 * <p>领域定位（对齐设计文档）：消费计划域「补货需求」，按供应商拆单转 PO。
 * 聚合不变式：
 * - 只有 CONFIRMED 状态可转 PO
 * - 转出数量不能超过需求量
 * - 全部行转完 → CONVERTED（终态）
 */
public class Requisition extends AggregateRoot<String> {

    private final String requisitionId;
    private final String reqNo;             // 需求单号 REQ-YYYYMMDD-XXXX
    private final String source;            // 来源：PLAN（计划域推送）/ MANUAL（人工）
    private final String createdBy;
    private String remark;
    private RequisitionStatus status;
    private final List<ReqLine> lines = new ArrayList<>();

    public Requisition(String requisitionId, String reqNo, String source,
                       String createdBy, String remark) {
        if (reqNo == null || reqNo.isBlank()) throw new IllegalArgumentException("reqNo 不能为空");
        this.requisitionId = requisitionId;
        this.reqNo = reqNo;
        this.source = source == null || source.isBlank() ? "MANUAL" : source;
        this.createdBy = createdBy;
        this.remark = remark;
        this.status = RequisitionStatus.DRAFT;
    }

    @Override
    public String id() { return requisitionId; }

    /** 草稿态加行（要求带建议供应商——电商拆单依据）。 */
    public void addLine(ReqLine line) {
        if (status != RequisitionStatus.DRAFT) {
            throw new IllegalStateException("只有草稿可加行，当前：" + status);
        }
        if (lines.stream().anyMatch(l -> l.getSku().equals(line.getSku()))) {
            throw new IllegalStateException("行项 SKU 重复：" + line.getSku());
        }
        lines.add(line);
    }

    public void loadLines(List<ReqLine> loaded) {
        this.lines.clear();
        if (loaded != null) this.lines.addAll(loaded);
    }

    /** 确认（敲定补货计划）。发布 RequisitionConfirmedEvent。 */
    public void confirm() {
        if (status != RequisitionStatus.DRAFT) {
            throw new IllegalStateException("当前状态 " + status + " 不允许「确认」（需 DRAFT）");
        }
        if (lines.isEmpty()) throw new IllegalStateException("空需求不可确认");
        this.status = RequisitionStatus.CONFIRMED;
        registerEvent(new RequisitionConfirmedEvent(DomainEvent.meta(), requisitionId, reqNo,
                lines.size(), java.time.Instant.now()));
    }

    public void cancel() {
        if (status == RequisitionStatus.CONVERTED) {
            throw new IllegalStateException("已全部转出，不可取消");
        }
        this.status = RequisitionStatus.CANCELLED;
    }

    /**
     * 转出：按建议供应商归组行项（电商拆单核心），返回 supplierId → [行] 的分组。
     * 调用方（应用层）按分组逐组创建 PO，创建成功后回调 markConverted 消耗数量。
     * 全部行转完 → CONVERTED 并发布 RequisitionConvertedEvent。
     */
    public Map<String, List<ReqLine>> groupBySupplier() {
        if (status != RequisitionStatus.CONFIRMED) {
            throw new IllegalStateException("只有已确认需求可转 PO，当前：" + status);
        }
        Map<String, List<ReqLine>> groups = new LinkedHashMap<>();
        for (ReqLine line : lines) {
            if (!line.isComplete()) {
                groups.computeIfAbsent(line.getSupplierId(), k -> new ArrayList<>()).add(line);
            }
        }
        return groups;
    }

    /** PO 创建成功后回调：按行消耗需求量。返回需求是否全部转完。 */
    public boolean markConverted(String lineId, BigDecimal qty) {
        if (status != RequisitionStatus.CONFIRMED) {
            throw new IllegalStateException("当前状态 " + status + " 不可转出");
        }
        ReqLine line = lines.stream()
                .filter(l -> l.getLineId().equals(lineId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("需求行不存在：" + lineId));
        line.convert(qty);
        boolean allDone = lines.stream().allMatch(ReqLine::isComplete);
        if (allDone) {
            this.status = RequisitionStatus.CONVERTED;
            registerEvent(new RequisitionConvertedEvent(DomainEvent.meta(), requisitionId,
                    reqNo, createdPoCount, java.time.Instant.now()));
        }
        return allDone;
    }

    /** 应用层转单成功后登记（用于事件内容）。 */
    private int createdPoCount = 0;
    public void recordPoCreated() { this.createdPoCount++; }

    public String getRequisitionId() { return requisitionId; }
    public String getReqNo() { return reqNo; }
    public String getSource() { return source; }
    public String getCreatedBy() { return createdBy; }
    public String getRemark() { return remark; }
    public RequisitionStatus getStatus() { return status; }
    public List<ReqLine> getLines() { return List.copyOf(lines); }

    public void loadStatus(RequisitionStatus s) { this.status = s; }
    public void loadRemark(String remark) { this.remark = remark; }
    public void loadPoCount(int c) { this.createdPoCount = c; }
}
