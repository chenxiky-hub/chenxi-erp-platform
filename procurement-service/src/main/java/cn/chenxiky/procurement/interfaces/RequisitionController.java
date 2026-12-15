package cn.chenxiky.procurement.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.procurement.application.RequisitionApplicationService;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import cn.chenxiky.procurement.domain.model.Requisition;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 备货需求接口：电商采购源头单据。
 * 权限：procurement:req:*。
 */
@RestController
@RequestMapping("/api/req")
public class RequisitionController {

    private final RequisitionApplicationService reqApp;

    public RequisitionController(RequisitionApplicationService reqApp) {
        this.reqApp = reqApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return R.ok(reqApp.list(pageNum, pageSize, status, keyword));
    }

    @GetMapping("/{requisitionId}")
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.get(requisitionId)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_procurement:po:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) body.get("lines");
        Requisition req = reqApp.create(
                body.get("source") == null ? "MANUAL" : String.valueOf(body.get("source")),
                currentIdentity(),
                body.get("remark") == null ? null : String.valueOf(body.get("remark")),
                lines);
        return R.ok(reqApp.toView(req));
    }

    @PostMapping("/{requisitionId}/confirm")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> confirm(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.confirm(requisitionId)));
    }

    @PostMapping("/{requisitionId}/cancel")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.cancel(requisitionId)));
    }

    /**
     * 转单：按建议供应商拆成多个 PO（草稿，补价后走审批链路）。
     * 返回 {requisition: 需求终态, pos: 创建的 PO 列表}。
     */
    @PostMapping("/{requisitionId}/convert")
    @PreAuthorize("hasAuthority('PERM_procurement:po:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> convert(@PathVariable String requisitionId,
                                           @RequestBody(required = false) Map<String, String> body) {
        String currency = body == null ? "CNY" : body.getOrDefault("currency", "CNY");
        List<PurchaseOrder> pos = reqApp.convertToPo(requisitionId, currency, currentIdentity());
        Requisition req = reqApp.get(requisitionId);
        return R.ok(Map.of(
                "requisition", reqApp.toView(req),
                "pos", pos.stream().map(p -> poViewOf(p)).toList()));
    }

    private Map<String, Object> poViewOf(PurchaseOrder po) {
        // 简版视图（完整视图走 PO 接口）
        return Map.of(
                "poId", po.getPoId(),
                "poNo", po.getPoNo(),
                "supplierId", po.getSupplierId(),
                "lineCount", po.getLines().size(),
                "status", po.getStatus().name());
    }

    private static String currentIdentity() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth == null || auth.getPrincipal() == null ? null : String.valueOf(auth.getPrincipal());
    }
}
