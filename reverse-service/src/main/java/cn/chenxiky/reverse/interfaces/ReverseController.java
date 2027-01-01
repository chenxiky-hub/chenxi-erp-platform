package cn.chenxiky.reverse.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.reverse.application.ReverseApplicationService;
import cn.chenxiky.reverse.domain.model.ReturnOrder;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 逆向接口：
 * - 建单（四种类型）→ submit 进 REVERSE 审批链 → approval-result 终态回写
 * - 收货（需收货类型）→ 退款/补发（按类型分流）→ 关单
 * 权限：reverse:return:*。
 */
@RestController
@RequestMapping("/api/reverse/returns")
public class ReverseController {

    private final ReverseApplicationService reverseApp;

    public ReverseController(ReverseApplicationService reverseApp) {
        this.reverseApp = reverseApp;
    }

    /** 建单（OPEN）。 */
    @PostMapping
    @PreAuthorize("hasAuthority('PERM_reverse:return:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        ReturnOrder order = reverseApp.create(
                (String) body.get("type"),
                (String) body.get("scOrderNo"),
                (String) body.getOrDefault("platform", ""),
                (String) body.get("skuCode"),
                intOf(body, "qty"),
                body.get("amount") == null ? BigDecimal.ZERO
                        : new BigDecimal(String.valueOf(body.get("amount"))),
                (String) body.getOrDefault("currency", "CNY"),
                (String) body.get("reason"),
                (String) body.get("remark"));
        return R.ok(reverseApp.toView(order));
    }

    /** 提交审批（REVERSE 链）。 */
    @PostMapping("/{returnId}/submit")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submit(@PathVariable String returnId) {
        return R.ok(reverseApp.toView(reverseApp.submit(returnId, currentIdentity())));
    }

    /** 审批终态回写（审批域事件/人工通知入口，幂等）。 */
    @PostMapping("/{returnId}/approval-result")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> approvalResult(@PathVariable String returnId,
                                                 @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.parseBoolean(String.valueOf(body.getOrDefault("approved", "true")));
        String approvalId = body.get("approvalId") == null ? "" : String.valueOf(body.get("approvalId"));
        String reason = body.get("reason") == null ? "" : String.valueOf(body.get("reason"));
        return R.ok(reverseApp.toView(reverseApp.onApprovalFinished(returnId, approved, approvalId, reason)));
    }

    /** 收货（买家寄回，仅 RETURN_REFUND / REPLACE）。 */
    @PostMapping("/{returnId}/receive")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> receive(@PathVariable String returnId,
                                          @RequestBody Map<String, Object> body) {
        return R.ok(reverseApp.toView(reverseApp.receive(returnId, (String) body.get("trackingNo"))));
    }

    /** 退款（RETURN_REFUND 收货后 / CLAIM 审批后）。 */
    @PostMapping("/{returnId}/refund")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> refund(@PathVariable String returnId) {
        return R.ok(reverseApp.toView(reverseApp.refund(returnId)));
    }

    /** 补发/换货发出（REISSUE 审批后 / REPLACE 收货后）。 */
    @PostMapping("/{returnId}/reship")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> reship(@PathVariable String returnId,
                                         @RequestBody Map<String, Object> body) {
        return R.ok(reverseApp.toView(reverseApp.reship(returnId, (String) body.get("reshipNo"))));
    }

    /** 关单（REFUNDED / RESHIPPED → CLOSED）。 */
    @PostMapping("/{returnId}/close")
    @PreAuthorize("hasAuthority('PERM_reverse:return:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> close(@PathVariable String returnId,
                                        @RequestBody(required = false) Map<String, Object> body) {
        String remark = body == null ? null : (String) body.get("remark");
        return R.ok(reverseApp.toView(reverseApp.close(returnId, remark)));
    }

    /** 详情。 */
    @GetMapping("/{returnId}")
    @PreAuthorize("hasAuthority('PERM_reverse:return:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String returnId) {
        return R.ok(reverseApp.toView(reverseApp.get(returnId)));
    }

    /** 分页列表（status / scOrderNo 过滤）。 */
    @GetMapping
    @PreAuthorize("hasAuthority('PERM_reverse:return:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(@RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "20") int pageSize,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String scOrderNo) {
        return R.ok(reverseApp.list(pageNum, pageSize, status, scOrderNo));
    }

    private static String currentIdentity() {
        var auth = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        return auth == null || auth.getPrincipal() == null ? null : String.valueOf(auth.getPrincipal());
    }

    private static int intOf(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? 0 : Integer.parseInt(String.valueOf(v));
    }
}
