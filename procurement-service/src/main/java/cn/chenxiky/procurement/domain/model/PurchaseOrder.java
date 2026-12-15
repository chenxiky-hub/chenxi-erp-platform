package cn.chenxiky.procurement.domain.model;

import cn.chenxiky.common.ddd.AggregateRoot;
import cn.chenxiky.common.ddd.DomainEvent;
import cn.chenxiky.procurement.domain.event.PoIssuedEvent;
import cn.chenxiky.procurement.domain.event.PoReceivedEvent;
import cn.chenxiky.procurement.domain.event.PoSealedEvent;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * PurchaseOrder 聚合根：采购订单（poNo 为跨系统对账主键）。
 *
 * <p>聚合边界：PO 头 + 行项；审批记录是关联实体（追加式，不修改）。
 * 状态机守卫见 {@link PoStatus}。
 *
 * <p>电商采购增强（v2）：
 * - 交期管理：下推必填承诺交期（断货=断销售，交期是电商采购的命根子）
 * - 质检收货：receive 带到货/不良拆分，不良品进 rejectedQty 不推进收货
 * - 逾期判定：isOverdue() 供每日扫描（催交 Agent 数据底座）
 */
public class PurchaseOrder extends AggregateRoot<String> {

    private final String poId;
    private final String poNo;            // 业务单号（PO-YYYYMMDD-XXXX）
    private final String supplierId;      // 供应商（身份域 identityId）
    private final String currency;
    private final String createdBy;       // 请购人 identityId
    private PoStatus status;
    private String approvalId;            // 审批单号（APPROVED 后填）
    private String sealFileUrl;           // 盖章回传文件
    private String remark;
    private LocalDate promisedDate;       // 承诺交期（下推必填）
    private final List<PoLine> lines = new ArrayList<>();
    /** 超收容差（比例），由应用层从配置注入。 */
    private final BigDecimal overReceiptRatio;

    public PurchaseOrder(String poId, String poNo, String supplierId, String currency,
                         String createdBy, String remark, BigDecimal overReceiptRatio) {
        if (poNo == null || poNo.isBlank()) throw new IllegalArgumentException("poNo 不能为空");
        if (supplierId == null || supplierId.isBlank()) throw new IllegalArgumentException("供应商不能为空");
        this.poId = poId;
        this.poNo = poNo;
        this.supplierId = supplierId;
        this.currency = currency == null || currency.isBlank() ? "CNY" : currency;
        this.createdBy = createdBy;
        this.remark = remark;
        this.status = PoStatus.DRAFT;
        this.overReceiptRatio = overReceiptRatio == null ? new BigDecimal("0.05") : overReceiptRatio;
    }

    @Override
    public String id() { return poId; }

    // ===== 行项 =====

    /** 草稿态加行项。 */
    public void addLine(PoLine line) {
        requireDraft("加行项");
        if (lines.stream().anyMatch(l -> l.getSku().equals(line.getSku()))) {
            throw new IllegalStateException("行项 SKU 重复：" + line.getSku());
        }
        this.lines.add(line);
    }

    /** 仓储重建用。 */
    public void loadLines(List<PoLine> loaded) {
        this.lines.clear();
        if (loaded != null) this.lines.addAll(loaded);
    }

    // ===== 状态流转 =====

    /** 提交审批：必须有行项。 */
    public void submit() {
        requireDraft("提交审批");
        if (lines.isEmpty()) throw new IllegalStateException("空 PO 不可提交审批");
        this.status = PoStatus.SUBMITTED;
    }

    /** 审批通过 / 驳回。 */
    public void approve(String approvalId) {
        if (status != PoStatus.SUBMITTED) throw notAllowed("审批", PoStatus.SUBMITTED);
        this.approvalId = approvalId;
        this.status = PoStatus.APPROVED;
    }

    public void reject(String approvalId) {
        if (status != PoStatus.SUBMITTED) throw notAllowed("驳回", PoStatus.SUBMITTED);
        this.approvalId = approvalId;
        this.status = PoStatus.REJECTED;
    }

    /** 下推供应商（PO 发出）。电商口径：必须带承诺交期。发布 PoIssuedEvent → 库存域可算在途。 */
    public void issue(LocalDate promisedDate) {
        if (status != PoStatus.APPROVED) throw notAllowed("下推", PoStatus.APPROVED);
        if (promisedDate == null) {
            throw new IllegalArgumentException("下推必须带承诺交期（电商断货=断销售）");
        }
        this.promisedDate = promisedDate;
        this.status = PoStatus.ISSUED;
        registerEvent(new PoIssuedEvent(DomainEvent.meta(), poId, poNo, supplierId,
                totalAmount().toPlainString(), currency, Instant.now()));
    }

    /** 盖章回传（供应商确认）。发布 PoSealedEvent → 收货前置完成。 */
    public void seal(String sealFileUrl) {
        if (status != PoStatus.ISSUED) throw notAllowed("盖章回传", PoStatus.ISSUED);
        if (sealFileUrl == null || sealFileUrl.isBlank()) {
            throw new IllegalArgumentException("盖章回传必须带文件凭证");
        }
        this.sealFileUrl = sealFileUrl;
        this.status = PoStatus.SEALED;
        registerEvent(new PoSealedEvent(DomainEvent.meta(), poId, poNo, supplierId, Instant.now()));
    }

    /**
     * 质检收货（电商口径：来料质检拆良品/不良品）。
     *
     * @param arrivedQty   本次到货数量
     * @param rejectedQty  本次质检不良数量（退换货待处理，不推进收货）
     */
    public void receiveWithQc(String lineId, BigDecimal arrivedQty, BigDecimal rejectedQty) {
        if (status != PoStatus.SEALED && status != PoStatus.PARTIAL) {
            throw notAllowed("收货", PoStatus.SEALED);
        }
        if (rejectedQty == null || rejectedQty.signum() < 0) rejectedQty = BigDecimal.ZERO;
        if (arrivedQty == null || arrivedQty.signum() <= 0) {
            throw new IllegalArgumentException("到货数量必须大于 0");
        }
        if (rejectedQty.compareTo(arrivedQty) > 0) {
            throw new IllegalArgumentException("不良数量不能超过到货数量");
        }
        PoLine line = lines.stream()
                .filter(l -> l.getLineId().equals(lineId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("行项不存在：" + lineId));
        // 良品入库推进（不良的不进 receivedQty，等退换补货或冲销）
        BigDecimal goodQty = arrivedQty.subtract(rejectedQty);
        if (goodQty.signum() > 0) {
            receive(lineId, goodQty);
        }
        if (rejectedQty.signum() > 0) {
            line.recordRejected(rejectedQty);
        }
    }

    /**
     * 收货确认（按行推进）。发布 PoReceivedEvent → 财务域可挂应付。
     * 全部行收齐 → RECEIVED；部分 → PARTIAL。
     */
    public void receive(String lineId, BigDecimal increment) {
        if (status != PoStatus.SEALED && status != PoStatus.PARTIAL) {
            throw notAllowed("收货", PoStatus.SEALED);
        }
        PoLine line = lines.stream()
                .filter(l -> l.getLineId().equals(lineId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("行项不存在：" + lineId));
        // 超收容差校验（聚合统一口径）
        BigDecimal ceiling = line.getQty().multiply(BigDecimal.ONE.add(overReceiptRatio))
                .setScale(2, RoundingMode.UP);
        if (line.getReceivedQty().add(increment).compareTo(ceiling) > 0) {
            throw new IllegalStateException(String.format(
                    "超收超出容差：行 %s 收货 %s 超出上限 %s（容差 %s%%）",
                    lineId, line.getReceivedQty().add(increment), ceiling.toPlainString(),
                    overReceiptRatio.multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString()));
        }
        line.receive(increment);
        boolean allDone = lines.stream().allMatch(PoLine::isComplete);
        this.status = allDone ? PoStatus.RECEIVED : PoStatus.PARTIAL;
        if (allDone) {
            registerEvent(new PoReceivedEvent(DomainEvent.meta(), poId, poNo, supplierId,
                    totalReceivedAmount().toPlainString(), currency, Instant.now()));
        }
    }

    /** 对账结算（财务域确认后回写；简化为人工触发终态）。 */
    public void settle() {
        if (status != PoStatus.RECEIVED) throw notAllowed("对账结算", PoStatus.RECEIVED);
        this.status = PoStatus.SETTLED;
    }

    /**
     * 逾期判定（催交 Agent 数据底座）：
     * 已下推但未收齐（ISSUED/SEALED/PARTIAL）且承诺交期已过 = 逾期。
     */
    public boolean isOverdue(LocalDate today) {
        if (status != PoStatus.ISSUED && status != PoStatus.SEALED && status != PoStatus.PARTIAL) {
            return false;
        }
        return promisedDate != null && promisedDate.isBefore(today);
    }

    /** 逾期天数（未逾期返回 0）。 */
    public long overdueDays(LocalDate today) {
        return isOverdue(today) ? java.time.temporal.ChronoUnit.DAYS.between(promisedDate, today) : 0;
    }

    // ===== 查询 =====

    public BigDecimal totalAmount() {
        return lines.stream().map(PoLine::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalReceivedAmount() {
        return lines.stream().map(l -> l.getReceivedQty().multiply(l.getUnitPrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getPoId() { return poId; }
    public String getPoNo() { return poNo; }
    public String getSupplierId() { return supplierId; }
    public String getCurrency() { return currency; }
    public String getCreatedBy() { return createdBy; }
    public PoStatus getStatus() { return status; }
    public String getApprovalId() { return approvalId; }
    public String getSealFileUrl() { return sealFileUrl; }
    public String getRemark() { return remark; }
    public LocalDate getPromisedDate() { return promisedDate; }
    public List<PoLine> getLines() { return List.copyOf(lines); }
    public BigDecimal getOverReceiptRatio() { return overReceiptRatio; }

    // ===== 仓储重建专用（不走状态机守卫） =====

    public void loadStatus(PoStatus s) { this.status = s; }
    public void loadApproval(String approvalId) { this.approvalId = approvalId; }
    public void loadSealFile(String url) { this.sealFileUrl = url; }
    public void loadPromisedDate(LocalDate d) { this.promisedDate = d; }

    // ===== 内部守卫 =====

    private void requireDraft(String action) {
        if (status != PoStatus.DRAFT) {
            throw notAllowed(action, PoStatus.DRAFT);
        }
    }

    private IllegalStateException notAllowed(String action, PoStatus expected) {
        return new IllegalStateException(
                String.format("当前状态 %s 不允许「%s」（需 %s）", status, action, expected));
    }
}
