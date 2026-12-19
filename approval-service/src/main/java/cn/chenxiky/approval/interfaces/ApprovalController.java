package cn.chenxiky.approval.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.approval.application.ApprovalApplicationService;
import cn.chenxiky.approval.domain.model.ApprovalTicket;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 审批接口：提交（分档路由）/ 审批 / 撤回 / 我的待办 / 列表。
 * 权限：approval:ticket:*。
 */
@RestController
@RequestMapping("/api/approval")
public class ApprovalController {

    private final ApprovalApplicationService approvalApp;

    public ApprovalController(ApprovalApplicationService approvalApp) {
        this.approvalApp = approvalApp;
    }

    /**
     * 提交审批（业务域调用）。
     * 返回 AUTO_APPROVED（免审）或 TICKET_CREATED（进入审批链）。
     */
    @PostMapping("/submit")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:submit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submit(@RequestBody Map<String, Object> body) {
        BigDecimal amount = body.get("amount") == null ? null
                : new BigDecimal(String.valueOf(body.get("amount")));
        return R.ok(approvalApp.submit(
                (String) body.get("bizType"),
                (String) body.get("bizId"),
                body.get("bizNo") == null ? "" : String.valueOf(body.get("bizNo")),
                amount,
                body.get("currency") == null ? "CNY" : String.valueOf(body.get("currency")),
                currentIdentity(),
                body.get("summary") == null ? "" : String.valueOf(body.get("summary"))));
    }

    /** 审批（通过/驳回）。 */
    @PostMapping("/{ticketId}/act")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:act') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> act(@PathVariable String ticketId,
                                      @RequestBody Map<String, Object> body) {
        boolean approve = Boolean.parseBoolean(String.valueOf(body.getOrDefault("approve", "true")));
        ApprovalTicket t = approvalApp.act(ticketId, currentIdentity(), approve,
                body.get("comment") == null ? null : String.valueOf(body.get("comment")));
        return R.ok(approvalApp.toView(t, null));
    }

    @PostMapping("/{ticketId}/cancel")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:submit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> cancel(@PathVariable String ticketId) {
        return R.ok(approvalApp.toView(approvalApp.cancel(ticketId, currentIdentity()), null));
    }

    // ===== 流程配置管理（页面配置化） =====

    @GetMapping("/flow-configs")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:act') or hasAuthority('ROLE_ADMIN')")
    public R<Object> listFlowConfigs() {
        return R.ok(approvalApp.listFlowConfigs());
    }

    /** 保存配置（新增或更新）：页面编辑器提交，即时生效（无需重启）。 */
    @PostMapping("/flow-configs")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:act') or hasAuthority('ROLE_ADMIN')")
    @SuppressWarnings("unchecked")
    public R<Map<String, Object>> saveFlowConfig(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> tiers = (List<Map<String, Object>>) body.get("tiers");
        return R.ok(approvalApp.saveFlowConfig(
                (String) body.get("bizType"),
                (String) body.get("bizName"),
                body.get("ticketPrefix") == null ? "APPR" : String.valueOf(body.get("ticketPrefix")),
                tiers == null ? List.of() : tiers,
                Boolean.parseBoolean(String.valueOf(body.getOrDefault("enabled", "true"))),
                body.get("remark") == null ? null : String.valueOf(body.get("remark")),
                currentIdentity()));
    }

    /** 我的待办。 */
    @GetMapping("/my-pending")
    @PreAuthorize("isAuthenticated()")
    public R<Map<String, Object>> myPending(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(approvalApp.myPending(currentIdentity(), pageNum, pageSize));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_approval:ticket:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String bizType) {
        return R.ok(approvalApp.list(pageNum, pageSize, status, bizType));
    }

    @GetMapping("/{ticketId}")
    @PreAuthorize("hasAuthority('PERM_approval:ticket:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String ticketId) {
        return R.ok(approvalApp.toView(approvalApp.get(ticketId), null));
    }

    private static String currentIdentity() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth == null || auth.getPrincipal() == null ? null : String.valueOf(auth.getPrincipal());
    }
}
