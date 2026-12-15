package cn.chenxiky.procurement.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.procurement.domain.model.PoLine;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.model.ReqLine;
import cn.chenxiky.procurement.domain.model.Requisition;
import cn.chenxiky.procurement.domain.repository.PurchaseOrderRepository;
import cn.chenxiky.procurement.domain.repository.RequisitionRepository;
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
 * 备货需求应用服务：电商采购源头用例。
 * 核心用例：创建需求（计划域推/人工）→ 确认 → 转单（按供应商拆成多个 PO）。
 */
@Service
public class RequisitionApplicationService {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final RequisitionRepository reqRepository;
    private final PurchaseOrderRepository poRepository;
    private final BigDecimal overReceiptRatio;

    public RequisitionApplicationService(RequisitionRepository reqRepository,
                                         PurchaseOrderRepository poRepository,
                                         @org.springframework.beans.factory.annotation.Value(
                                                 "${procurement.po.over-receipt-ratio:0.05}") BigDecimal overReceiptRatio) {
        this.reqRepository = reqRepository;
        this.poRepository = poRepository;
        this.overReceiptRatio = overReceiptRatio;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status, String keyword) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<Requisition> rows = reqRepository.findPage((num - 1) * size, size, status, keyword);
        long total = reqRepository.count(status, keyword);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public Requisition get(String requisitionId) {
        return reqRepository.findById(requisitionId)
                .orElseThrow(() -> new BizException(404, "需求不存在：" + requisitionId));
    }

    // ===== 用例 =====

    /** 创建需求（草稿 + 行项，行项必须带建议供应商）。 */
    @Transactional
    public Requisition create(String source, String createdBy, String remark,
                              List<Map<String, Object>> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new BizException(400, "备货需求至少需要一行（SKU+数量+建议供应商）");
        }
        String reqId = "req-" + UUID.randomUUID();
        Requisition req = new Requisition(reqId, nextReqNo(), source, createdBy, remark);
        for (Map<String, Object> line : lines) {
            String supplierId = line.get("supplierId") == null ? null : String.valueOf(line.get("supplierId"));
            if (supplierId == null || supplierId.isBlank()) {
                throw new BizException(400, "行项缺建议供应商（按供应商拆单的前提）：" + line.get("sku"));
            }
            req.addLine(new ReqLine(
                    "rl-" + UUID.randomUUID(), reqId,
                    String.valueOf(line.get("sku")),
                    toBd(line.get("qty")),
                    supplierId,
                    line.get("remark") == null ? null : String.valueOf(line.get("remark"))));
        }
        return reqRepository.save(req);
    }

    @Transactional
    public Requisition confirm(String requisitionId) {
        Requisition req = get(requisitionId);
        try {
            req.confirm();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return reqRepository.save(req);
    }

    @Transactional
    public Requisition cancel(String requisitionId) {
        Requisition req = get(requisitionId);
        try {
            req.cancel();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return reqRepository.save(req);
    }

    /**
     * 转单（电商核心）：按建议供应商分组拆成多个 PO（草稿态，价格人工补充后走审批）。
     * 同供应商的多个 SKU 合成一个 PO；返回创建的 PO 列表。
     */
    @Transactional
    public List<PurchaseOrder> convertToPo(String requisitionId, String currency, String createdBy) {
        Requisition req = get(requisitionId);
        Map<String, List<ReqLine>> groups;
        try {
            groups = req.groupBySupplier();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        if (groups.isEmpty()) {
            throw new BizException(409, "没有可转的行（全部转完或已取消）");
        }
        List<PurchaseOrder> created = new ArrayList<>();
        for (Map.Entry<String, List<ReqLine>> entry : groups.entrySet()) {
            String supplierId = entry.getKey();
            List<ReqLine> groupLines = entry.getValue();
            String poId = "po-" + UUID.randomUUID();
            PurchaseOrder po = new PurchaseOrder(poId, nextPoNo(), supplierId, currency,
                    createdBy, "由需求 " + req.getReqNo() + " 拆单生成", overReceiptRatio);
            for (ReqLine rl : groupLines) {
                // 转单价格：电商场景从供应商报价带出；此处先 0 待人工补价（审批前必改）
                po.addLine(new PoLine("pl-" + UUID.randomUUID(), poId, rl.getSku(),
                        rl.getQty().subtract(rl.getConvertedQty()), BigDecimal.ZERO, rl.getRemark()));
                req.markConverted(rl.getLineId(), rl.getQty().subtract(rl.getConvertedQty()));
            }
            req.recordPoCreated();
            poRepository.save(po);
            created.add(po);
        }
        reqRepository.save(req);
        return created;
    }

    // ===== 视图 =====

    public Map<String, Object> toView(Requisition req) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("requisitionId", req.getRequisitionId());
        view.put("reqNo", req.getReqNo());
        view.put("source", req.getSource());
        view.put("status", req.getStatus().name());
        view.put("createdBy", req.getCreatedBy() == null ? "" : req.getCreatedBy());
        view.put("remark", req.getRemark() == null ? "" : req.getRemark());
        view.put("lineCount", req.getLines().size());
        view.put("lines", req.getLines().stream().map(l -> {
            Map<String, Object> lv = new LinkedHashMap<>();
            lv.put("lineId", l.getLineId());
            lv.put("sku", l.getSku());
            lv.put("qty", l.getQty().toPlainString());
            lv.put("supplierId", l.getSupplierId());
            lv.put("convertedQty", l.getConvertedQty().toPlainString());
            lv.put("pending", l.getQty().subtract(l.getConvertedQty()).toPlainString());
            lv.put("remark", l.getRemark() == null ? "" : l.getRemark());
            return lv;
        }).toList());
        return view;
    }

    private String nextReqNo() {
        return "REQ-" + LocalDate.now().format(NO_FMT) + "-"
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private String nextPoNo() {
        return "PO-" + LocalDate.now().format(NO_FMT) + "-"
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private static BigDecimal toBd(Object raw) {
        if (raw == null) throw new IllegalArgumentException("数量不能为空");
        if (raw instanceof Number n) return BigDecimal.valueOf(n.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        try {
            return new BigDecimal(String.valueOf(raw)).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("数量格式不正确：" + raw);
        }
    }
}
