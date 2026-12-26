package cn.chenxiky.planning.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.planning.application.PlanningApplicationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 计划域接口：备货需求创建/提交/回写 + 预测参数管理。
 * 权限：planning:req:*。
 */
@RestController
@RequestMapping("/api/planning")
public class PlanningController {

    private final PlanningApplicationService planningApp;
    private final String internalSecret;

    public PlanningController(PlanningApplicationService planningApp,
                              @Value("${internal.token:cxky-internal-2026}") String internalSecret) {
        this.planningApp = planningApp;
        this.internalSecret = internalSecret;
    }

    @GetMapping("/req/list")
    @PreAuthorize("hasAuthority('PERM_planning:req:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String skuCode) {
        return R.ok(planningApp.list(pageNum, pageSize, status, skuCode));
    }

    @GetMapping("/req/{reqId}")
    @PreAuthorize("hasAuthority('PERM_planning:req:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable String reqId) {
        return R.ok(planningApp.toView(planningApp.get(reqId)));
    }

    /** 创建备货需求（传销量窗口 + 水位快照，本域算预测与建议量）。 */
    @PostMapping("/req")
    @PreAuthorize("hasAuthority('PERM_planning:req:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Integer> sales = (Map<String, Integer>) body.get("salesByWindow");
        BigDecimal unitCost = body.get("unitCost") == null ? null
                : new BigDecimal(String.valueOf(body.get("unitCost")));
        BigDecimal zOverride = body.get("zFactor") == null ? null
                : new BigDecimal(String.valueOf(body.get("zFactor")));
        return R.ok(planningApp.toView(planningApp.create(
                (String) body.get("skuCode"),
                (String) body.get("warehouseId"),
                sales,
                intOf(body, "currentAvailable"),
                intOf(body, "reorderPoint"),
                unitCost,
                zOverride,
                (String) body.getOrDefault("createdBy", "api"),
                (String) body.get("remark"))));
    }

    /** 提交（OTB 卡控 + 审批域）。 */
    @PostMapping("/req/{reqId}/submit")
    @PreAuthorize("hasAuthority('PERM_planning:req:submit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> submit(@PathVariable String reqId) {
        return R.ok(planningApp.toView(planningApp.submit(reqId)));
    }

    /**
     * 审批结果回写（审批域 → 计划域）。
     * 服务间调用：X-Internal-Token 密钥校验（与采购域回写同模式）。
     */
    @PostMapping("/req/{reqId}/approval-result")
    public R<Map<String, Object>> approvalResult(@PathVariable String reqId,
                                                 @RequestBody Map<String, Object> body,
                                                 @RequestHeader(value = "X-Internal-Token", required = false) String internalToken) {
        if (internalToken == null || !internalToken.equals(internalSecret)) {
            return R.fail(401, "内部调用未授权");
        }
        boolean approved = Boolean.parseBoolean(String.valueOf(body.getOrDefault("approved", "true")));
        String reason = body.get("reason") == null ? null : String.valueOf(body.get("reason"));
        return R.ok(planningApp.toView(planningApp.onApprovalFinished(reqId, approved, reason)));
    }

    /** 采购域下推 PO 完成回写（X-Internal-Token 同上）。 */
    @PostMapping("/req/{reqId}/converted")
    public R<Map<String, Object>> converted(@PathVariable String reqId,
                                            @RequestBody Map<String, Object> body,
                                            @RequestHeader(value = "X-Internal-Token", required = false) String internalToken) {
        if (internalToken == null || !internalToken.equals(internalSecret)) {
            return R.fail(401, "内部调用未授权");
        }
        return R.ok(planningApp.toView(planningApp.onConverted(reqId, (String) body.get("poNo"))));
    }

    private static int intOf(Map<String, Object> body, String key) {
        return Integer.parseInt(String.valueOf(body.get(key)));
    }
}
