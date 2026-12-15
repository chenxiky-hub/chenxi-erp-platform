package cn.chenxiky.procurement.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.procurement.domain.model.PoLine;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.repository.PurchaseOrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * PO 应用服务：创建/审批/下推/盖章/收货/结算用例编排。
 * 状态机守卫在聚合内（领域不变式），这里只做编排与查询。
 */
@Service
public class PoApplicationService {

    private static final DateTimeFormatter PO_NO_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PurchaseOrderRepository repository;
    private final BigDecimal overReceiptRatio;

    public PoApplicationService(PurchaseOrderRepository repository,
                                @Value("${procurement.po.over-receipt-ratio:0.05}") BigDecimal overReceiptRatio) {
        this.repository = repository;
        this.overReceiptRatio = overReceiptRatio;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String supplierId,
                                    String status, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<PurchaseOrder> rows = repository.findPage((num - 1) * size, size, supplierId, status, keyword);
        long total = repository.count(supplierId, status, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public PurchaseOrder get(String poId) {
        return repository.findById(poId)
                .orElseThrow(() -> new BizException(404, "PO 不存在：" + poId));
    }

    // ===== 用例 =====

    /** 创建 PO（草稿 + 行项）。poNo 自动生成：PO-YYYYMMDD-XXXX。 */
    @Transactional
    public PurchaseOrder create(String supplierId, String currency, String createdBy,
                                String remark, List<Map<String, Object>> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new BizException(400, "PO 至少需要一行行项");
        }
        String poId = "po-" + UUID.randomUUID();
        PurchaseOrder po = new PurchaseOrder(poId, nextPoNo(), supplierId, currency,
                createdBy, remark, overReceiptRatio);
        for (Map<String, Object> line : lines) {
            po.addLine(new PoLine(
                    "pl-" + UUID.randomUUID(),
                    poId,
                    String.valueOf(line.get("sku")),
                    toBd(line.get("qty")),
                    toBd(line.get("unitPrice")),
                    line.get("remark") == null ? null : String.valueOf(line.get("remark"))));
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder submit(String poId) {
        PurchaseOrder po = get(poId);
        try {
            po.submit();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder approve(String poId, String approvalId) {
        PurchaseOrder po = get(poId);
        try {
            po.approve(approvalId);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder reject(String poId, String approvalId) {
        PurchaseOrder po = get(poId);
        try {
            po.reject(approvalId);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder issue(String poId, String promisedDate) {
        PurchaseOrder po = get(poId);
        LocalDate pd = null;
        if (promisedDate != null && !promisedDate.isBlank()) {
            try {
                pd = LocalDate.parse(promisedDate);
            } catch (Exception e) {
                throw new BizException(400, "交期格式不正确（YYYY-MM-DD）：" + promisedDate);
            }
        }
        try {
            po.issue(pd);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    /** 逾期清单（催交 Agent 数据底座）：已下推未收齐且交期已过。 */
    public Map<String, Object> overdueList(int pageNum, int pageSize) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        LocalDate today = LocalDate.now();
        // 全量取 ISSUED/SEALED/PARTIAL 再过滤逾期（量小可接受；量大后续换 SQL 条件）
        List<PurchaseOrder> overdue = new java.util.ArrayList<>();
        for (String st : List.of("ISSUED", "SEALED", "PARTIAL")) {
            repository.findPage(0, 1000, null, st, null).stream()
                    .filter(po -> po.isOverdue(today))
                    .forEach(overdue::add);
        }
        long total = overdue.size();
        List<Map<String, Object>> rows = overdue.stream()
                .skip((long) (num - 1) * size)
                .limit(size)
                .map(po -> {
                    Map<String, Object> v = new java.util.LinkedHashMap<>(toView(po));
                    v.put("overdueDays", po.overdueDays(today));
                    return v;
                })
                .toList();
        return Map.of("rows", rows, "total", total, "pageNum", num, "pageSize", size);
    }

    @Transactional
    public PurchaseOrder seal(String poId, String sealFileUrl) {
        PurchaseOrder po = get(poId);
        try {
            po.seal(sealFileUrl);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder receive(String poId, String lineId, BigDecimal qty) {
        return receiveWithQc(poId, lineId, qty, null);
    }

    /** 质检收货（电商口径）：到货数 + 不良数，不良不推进收货。 */
    @Transactional
    public PurchaseOrder receiveWithQc(String poId, String lineId, BigDecimal arrivedQty, BigDecimal rejectedQty) {
        PurchaseOrder po = get(poId);
        try {
            po.receiveWithQc(lineId, arrivedQty, rejectedQty);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    @Transactional
    public PurchaseOrder settle(String poId) {
        PurchaseOrder po = get(poId);
        try {
            po.settle();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(po);
    }

    // ===== 辅助 =====

    private String nextPoNo() {
        return "PO-" + LocalDate.now().format(PO_NO_FMT) + "-"
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private static BigDecimal toBd(Object raw) {
        if (raw == null) throw new IllegalArgumentException("数量/单价不能为空");
        if (raw instanceof Number n) return BigDecimal.valueOf(n.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        try {
            return new BigDecimal(String.valueOf(raw)).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("数量/单价格式不正确：" + raw);
        }
    }

    /** 列表/详情视图。 */
    public Map<String, Object> toView(PurchaseOrder po) {
        Map<String, Object> view = new java.util.LinkedHashMap<>();
        view.put("poId", po.getPoId());
        view.put("poNo", po.getPoNo());
        view.put("supplierId", po.getSupplierId());
        view.put("currency", po.getCurrency());
        view.put("status", po.getStatus().name());
        view.put("totalAmount", po.totalAmount().toPlainString());
        view.put("lineCount", po.getLines().size());
        view.put("receivedAmount", po.totalReceivedAmount().toPlainString());
        view.put("approvalId", po.getApprovalId() == null ? "" : po.getApprovalId());
        view.put("sealFileUrl", po.getSealFileUrl() == null ? "" : po.getSealFileUrl());
        view.put("promisedDate", po.getPromisedDate() == null ? "" : po.getPromisedDate().toString());
        view.put("overdue", po.isOverdue(LocalDate.now()));
        view.put("remark", po.getRemark() == null ? "" : po.getRemark());
        view.put("lines", po.getLines().stream().map(l -> {
            Map<String, Object> lv = new java.util.LinkedHashMap<>();
            lv.put("lineId", l.getLineId());
            lv.put("sku", l.getSku());
            lv.put("qty", l.getQty().toPlainString());
            lv.put("unitPrice", l.getUnitPrice().toPlainString());
            lv.put("amount", l.amount().toPlainString());
            lv.put("receivedQty", l.getReceivedQty().toPlainString());
            lv.put("rejectedQty", l.getRejectedQty().toPlainString());
            lv.put("remark", l.getRemark() == null ? "" : l.getRemark());
            return lv;
        }).toList());
        return view;
    }
}
