package cn.chenxiky.procurement.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.procurement.domain.model.PoLine;
import cn.chenxiky.procurement.domain.model.PrLine;
import cn.chenxiky.procurement.domain.model.PrStatus;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.model.PurchaseRequest;
import cn.chenxiky.procurement.domain.repository.PurchaseOrderRepository;
import cn.chenxiky.procurement.domain.repository.PurchaseRequestRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 请购单（PR）应用服务：跟单工作台用例。
 * 链路：PR(DRAFT 待跟单) → 补价/核供应商 → 确认 → 下推（按供应商拆 PO，带价格）。
 */
@Service
public class PrApplicationService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final PurchaseRequestRepository prRepository;
    private final PurchaseOrderRepository poRepository;
    private final BigDecimal overReceiptRatio;

    public PrApplicationService(PurchaseRequestRepository prRepository,
                                PurchaseOrderRepository poRepository,
                                @Value("${procurement.po.over-receipt-ratio:0.05}") BigDecimal overReceiptRatio) {
        this.prRepository = prRepository;
        this.poRepository = poRepository;
        this.overReceiptRatio = overReceiptRatio;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<PurchaseRequest> rows = prRepository.findPage((num - 1) * size, size, status, keyword);
        long total = prRepository.count(status, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public PurchaseRequest get(String prId) {
        return prRepository.findById(prId)
                .orElseThrow(() -> new BizException(404, "请购单不存在：" + prId));
    }

    // ===== 跟单用例 =====

    /** 跟单补价/改供应商（按行，DRAFT 态）。 */
    @Transactional
    public PurchaseRequest confirmLine(String prId, String lineId, BigDecimal unitPrice, String supplierId) {
        PurchaseRequest pr = get(prId);
        try {
            pr.confirmLine(lineId, unitPrice, supplierId);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return prRepository.save(pr);
    }

    /** 批量补价（前端表格一次提交）。 */
    @Transactional
    public PurchaseRequest confirmLines(String prId, List<Map<String, Object>> lineUpdates) {
        PurchaseRequest pr = get(prId);
        for (Map<String, Object> u : lineUpdates) {
            try {
                pr.confirmLine(String.valueOf(u.get("lineId")),
                        toBd(u.get("unitPrice")),
                        u.get("supplierId") == null ? null : String.valueOf(u.get("supplierId")));
            } catch (IllegalStateException | IllegalArgumentException e) {
                throw new BizException(409, e.getMessage());
            }
        }
        return prRepository.save(pr);
    }

    /** 跟单整体确认（全部行已补价）。 */
    @Transactional
    public PurchaseRequest confirm(String prId) {
        PurchaseRequest pr = get(prId);
        try {
            pr.confirm();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return prRepository.save(pr);
    }

    @Transactional
    public PurchaseRequest cancel(String prId) {
        PurchaseRequest pr = get(prId);
        try {
            pr.cancel();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return prRepository.save(pr);
    }

    /**
     * 下推 PR：按供应商分组拆 PO（带跟单确认的价格，SUBMITTED 状态直接进入审批）。
     * 同供应商多 SKU 合成一 PO；返回创建的 PO。
     */
    @Transactional
    public List<PurchaseOrder> issue(String prId, String currency) {
        PurchaseRequest pr = get(prId);
        Map<String, List<PrLine>> groups;
        try {
            groups = pr.groupBySupplier();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        if (groups.isEmpty()) {
            throw new BizException(409, "没有可下推的行（全部转完或已取消）");
        }
        List<PurchaseOrder> created = new ArrayList<>();
        for (Map.Entry<String, List<PrLine>> entry : groups.entrySet()) {
            String supplierId = entry.getKey();
            List<PrLine> groupLines = entry.getValue();
            String poId = "po-" + UUID.randomUUID();
            PurchaseOrder po = new PurchaseOrder(poId, nextPoNo(), supplierId, currency,
                    pr.getCreatedBy(), "由请购单 " + pr.getPrNo() + " 下推生成", overReceiptRatio);
            for (PrLine pl : groupLines) {
                po.addLine(new PoLine("pl-" + UUID.randomUUID(), poId, pl.getSku(),
                        pl.getQty().subtract(pl.getConvertedQty()), pl.getUnitPrice(), pl.getRemark()));
                pr.markConverted(pl.getLineId(), pl.getQty().subtract(pl.getConvertedQty()));
            }
            pr.recordPoCreated();
            // 下推即提交审批（价格已确认，进入 PO 审批链路）
            po.submit();
            poRepository.save(po);
            created.add(po);
        }
        prRepository.save(pr);
        return created;
    }

    // ===== 视图 =====

    public Map<String, Object> toView(PurchaseRequest pr) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("prId", pr.getPrId());
        view.put("prNo", pr.getPrNo());
        view.put("requisitionId", pr.getRequisitionId() == null ? "" : pr.getRequisitionId());
        view.put("status", pr.getStatus().name());
        view.put("createdBy", pr.getCreatedBy() == null ? "" : pr.getCreatedBy());
        view.put("remark", pr.getRemark() == null ? "" : pr.getRemark());
        view.put("lineCount", pr.getLines().size());
        view.put("totalAmount", pr.getLines().stream()
                .map(PrLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add).toPlainString());
        view.put("unpricedCount", pr.getLines().stream()
                .filter(l -> l.getUnitPrice().signum() <= 0).count());
        view.put("lines", pr.getLines().stream().map(l -> {
            Map<String, Object> lv = new LinkedHashMap<>();
            lv.put("lineId", l.getLineId());
            lv.put("sku", l.getSku());
            lv.put("qty", l.getQty().toPlainString());
            lv.put("supplierId", l.getSupplierId());
            lv.put("unitPrice", l.getUnitPrice().toPlainString());
            lv.put("amount", l.amount().toPlainString());
            lv.put("convertedQty", l.getConvertedQty().toPlainString());
            lv.put("remark", l.getRemark() == null ? "" : l.getRemark());
            return lv;
        }).toList());
        return view;
    }

    private String nextPoNo() {
        return "PO-" + LocalDate.now().format(NO_FMT) + "-"
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private static BigDecimal toBd(Object raw) {
        if (raw == null) throw new IllegalArgumentException("单价不能为空");
        if (raw instanceof Number n) return BigDecimal.valueOf(n.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        try {
            return new BigDecimal(String.valueOf(raw)).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("单价格式不正确：" + raw);
        }
    }
}
