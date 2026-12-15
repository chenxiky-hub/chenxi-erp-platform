package cn.chenxiky.procurement.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.procurement.application.RequisitionApplicationService;
import cn.chenxiky.procurement.domain.model.PurchaseRequest;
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

    @PostMapping("/{requisitionId}/submit")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submit(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.submit(requisitionId)));
    }

    @PostMapping("/{requisitionId}/approve")
    @PreAuthorize("hasAuthority('PERM_procurement:po:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> approve(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.approve(requisitionId)));
    }

    @PostMapping("/{requisitionId}/reject")
    @PreAuthorize("hasAuthority('PERM_procurement:po:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reject(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.reject(requisitionId)));
    }

    @PostMapping("/{requisitionId}/cancel")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String requisitionId) {
        return R.ok(reqApp.toView(reqApp.cancel(requisitionId)));
    }

    /**
     * 审批通过后生成请购单 PR（对齐上家链路：需求→审批→PR→跟单确认）。
     * 返回 {requisition: 需求终态, pr: 生成的请购单}。
     */
    @PostMapping("/{requisitionId}/generate-pr")
    @PreAuthorize("hasAuthority('PERM_procurement:po:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> generatePr(@PathVariable String requisitionId) {
        PurchaseRequest pr = reqApp.generatePr(requisitionId, currentIdentity());
        Requisition req = reqApp.get(requisitionId);
        return R.ok(Map.of(
                "requisition", reqApp.toView(req),
                "pr", prViewOf(pr)));
    }

    private Map<String, Object> prViewOf(PurchaseRequest pr) {
        return Map.of(
                "prId", pr.getPrId(),
                "prNo", pr.getPrNo(),
                "requisitionId", pr.getRequisitionId() == null ? "" : pr.getRequisitionId(),
                "lineCount", pr.getLines().size(),
                "status", pr.getStatus().name());
    }

    private static String currentIdentity() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth == null || auth.getPrincipal() == null ? null : String.valueOf(auth.getPrincipal());
    }
}
