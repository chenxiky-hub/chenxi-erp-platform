package cn.chenxiky.audit.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.audit.application.AuditApplicationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 审计域接口：跨域只读视图 / 留痕查询 / 受控导出。
 * 权限：audit:*——审计方（AUDITOR 主体）专用，跨租户只读。
 */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditApplicationService auditApp;

    public AuditController(AuditApplicationService auditApp) {
        this.auditApp = auditApp;
    }

    /** 跨域只读视图（访问即留痕，用途必填）。 */
    @GetMapping("/view/{domain}")
    @PreAuthorize("hasAuthority('PERM_audit:view:read') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> readView(@PathVariable String domain,
                                           @RequestParam(required = false) String subView,
                                           @RequestParam String purpose,
                                           HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String identityId = String.valueOf(auth == null ? null : auth.getPrincipal());
        return R.ok(auditApp.readView(domain, subView, identityId, "AUDITOR",
                purpose, request));
    }

    /** 审计可用域列表。 */
    @GetMapping("/domains")
    @PreAuthorize("hasAuthority('PERM_audit:view:read') or hasAuthority('ROLE_ADMIN')")
    public R<java.util.Set<String>> domains() {
        return R.ok(java.util.Set.of("inventory", "planning", "order",
                "fulfillment", "logistics", "finance"));
    }

    /** 留痕查询（append-only，只能查）。 */
    @GetMapping("/logs")
    @PreAuthorize("hasAuthority('PERM_audit:log:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> logs(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String identityId,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String action) {
        return R.ok(auditApp.listLogs(pageNum, pageSize, identityId, domain, action));
    }

    // ===== 受控导出 =====

    /** 申请导出（事由强制）。 */
    @PostMapping("/export")
    @PreAuthorize("hasAuthority('PERM_audit:export:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> createExport(@RequestBody Map<String, Object> body) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String requesterId = String.valueOf(auth == null ? null : auth.getPrincipal());
        return R.ok(auditApp.createExport(requesterId,
                (String) body.get("domain"),
                (String) body.get("entityScope"),
                (String) body.get("reason")));
    }

    /** 审批导出。 */
    @PostMapping("/export/{exportId}/approve")
    @PreAuthorize("hasAuthority('PERM_audit:export:approve') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> approveExport(@PathVariable String exportId,
                                                @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.parseBoolean(String.valueOf(body.getOrDefault("approved", "true")));
        return R.ok(auditApp.approveExport(exportId,
                (String) body.getOrDefault("approver", "audit-admin"), approved));
    }

    /** 执行导出（审批通过后；落水印+行数+EXPORT 留痕）。 */
    @PostMapping("/export/{exportId}/execute")
    @PreAuthorize("hasAuthority('PERM_audit:export:execute') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> executeExport(@PathVariable String exportId,
                                                HttpServletRequest request) {
        return R.ok(auditApp.executeExport(exportId, request));
    }

    @GetMapping("/export/list")
    @PreAuthorize("hasAuthority('PERM_audit:export:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> listExports(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status) {
        return R.ok(auditApp.listExports(pageNum, pageSize, status));
    }
}
