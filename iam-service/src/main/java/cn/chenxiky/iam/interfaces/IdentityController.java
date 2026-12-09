package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.IdentityApplicationService;
import cn.chenxiky.iam.domain.model.AccessGrant;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * IAM 管理接口：演示 3.1⑤⑦⑧ 三个用例的入口。
 * 真实权限校验在网关和各域（PEP），这里只是触发用例。
 */
@RestController
@RequestMapping("/api/internal/identity")
public class IdentityController {

    private final IdentityApplicationService applicationService;

    public IdentityController(IdentityApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /** 供应商准入通过 → 建账号 + 最小权限。 */
    @PostMapping("/partners")
    public R<Map<String, String>> createPartner(@RequestBody Map<String, String> body) {
        String id = applicationService.createPartner(
                body.get("name"), body.get("mobile"), body.get("vendorId"), body.get("approvalId"));
        return R.ok(Map.of("identityId", id));
    }

    /** 钉钉审批联动 → 审批凭证翻译成授权。 */
    @PostMapping("/{identityId}/grants")
    public R<Void> grantByApproval(@PathVariable String identityId, @RequestBody Map<String, String> body) {
        applicationService.grantByApproval(identityId,
                AccessGrant.DataScope.valueOf(body.getOrDefault("scope", "TENANT")),
                body.getOrDefault("operations", "read"),
                body.getOrDefault("approvalId", "manual"));
        return R.ok(null);
    }

    /** 离职禁用 → 改 status + 发领域事件（outbox）。 */
    @PostMapping("/{identityId}/disable")
    public R<Void> disable(@PathVariable String identityId) {
        applicationService.disableEmployee(identityId);
        return R.ok(null);
    }
}
