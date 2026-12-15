package cn.chenxiky.procurement.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.procurement.application.PoApplicationService;
import cn.chenxiky.procurement.domain.model.PurchaseOrder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * PO 接口：列表/详情/创建 + 状态流转端点。
 * 权限：procurement:po:*（PERM authority）。
 */
@RestController
@RequestMapping("/api/po")
public class PoController {

    private final PoApplicationService poApp;

    public PoController(PoApplicationService poApp) {
        this.poApp = poApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String supplierId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return R.ok(poApp.list(pageNum, pageSize, supplierId, status, keyword));
    }

    @GetMapping("/{poId}")
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String poId) {
        return R.ok(poApp.toView(poApp.get(poId)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_procurement:po:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) body.get("lines");
        PurchaseOrder po = poApp.create(
                (String) body.get("supplierId"),
                (String) body.get("currency"),
                currentIdentity(),
                (String) body.get("remark"),
                lines);
        return R.ok(poApp.toView(po));
    }

    @PostMapping("/{poId}/submit")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submit(@PathVariable String poId) {
        return R.ok(poApp.toView(poApp.submit(poId)));
    }

    @PostMapping("/{poId}/approve")
    @PreAuthorize("hasAuthority('PERM_procurement:po:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> approve(@PathVariable String poId,
                                          @RequestBody(required = false) Map<String, String> body) {
        String approvalId = body == null ? "APPR-" + System.currentTimeMillis() : body.getOrDefault("approvalId", "");
        return R.ok(poApp.toView(poApp.approve(poId, approvalId)));
    }

    @PostMapping("/{poId}/reject")
    @PreAuthorize("hasAuthority('PERM_procurement:po:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reject(@PathVariable String poId,
                                         @RequestBody(required = false) Map<String, String> body) {
        String approvalId = body == null ? "APPR-" + System.currentTimeMillis() : body.getOrDefault("approvalId", "");
        return R.ok(poApp.toView(poApp.reject(poId, approvalId)));
    }

    @PostMapping("/{poId}/issue")
    @PreAuthorize("hasAuthority('PERM_procurement:po:issue') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> issue(@PathVariable String poId,
                                        @RequestBody(required = false) Map<String, String> body) {
        // 电商口径：下推必带承诺交期（断货=断销售）
        String promisedDate = body == null ? null : body.get("promisedDate");
        return R.ok(poApp.toView(poApp.issue(poId, promisedDate)));
    }

    /** 逾期清单（催交数据底座）。 */
    @GetMapping("/overdue-list")
    @PreAuthorize("hasAuthority('PERM_procurement:po:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> overdueList(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(poApp.overdueList(pageNum, pageSize));
    }

    @PostMapping("/{poId}/seal")
    @PreAuthorize("hasAuthority('PERM_procurement:po:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> seal(@PathVariable String poId,
                                       @RequestBody Map<String, String> body) {
        return R.ok(poApp.toView(poApp.seal(poId, body.get("sealFileUrl"))));
    }

    @PostMapping("/{poId}/receive")
    @PreAuthorize("hasAuthority('PERM_procurement:po:receive') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> receive(@PathVariable String poId,
                                          @RequestBody Map<String, Object> body) {
        // 质检收货：qty=到货数，rejectedQty=不良数（可选，默认 0）
        BigDecimal qty = body.get("qty") == null ? null : new BigDecimal(String.valueOf(body.get("qty")));
        BigDecimal rejected = body.get("rejectedQty") == null ? null
                : new BigDecimal(String.valueOf(body.get("rejectedQty")));
        return R.ok(poApp.toView(poApp.receiveWithQc(poId, (String) body.get("lineId"), qty, rejected)));
    }

    @PostMapping("/{poId}/settle")
    @PreAuthorize("hasAuthority('PERM_procurement:po:settle') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> settle(@PathVariable String poId) {
        return R.ok(poApp.toView(poApp.settle(poId)));
    }

    private static String currentIdentity() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth == null || auth.getPrincipal() == null ? null : String.valueOf(auth.getPrincipal());
    }
}
