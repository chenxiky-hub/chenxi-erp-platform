package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.IdentityApplicationService;
import cn.chenxiky.iam.domain.model.AccessGrant;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.OutboxRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * IAM 管理接口：演示 3.1⑤⑦⑧ 三个用例的入口。
 * 真实权限校验在网关和各域（PEP），这里只是触发用例。
 */
@RestController
@RequestMapping("/api/internal/identity")
public class IdentityController {

    private final IdentityApplicationService applicationService;
    private final IdentityRepository identityRepository;
    private final OutboxRepository outboxRepository;

    public IdentityController(IdentityApplicationService applicationService,
                              IdentityRepository identityRepository,
                              OutboxRepository outboxRepository) {
        this.applicationService = applicationService;
        this.identityRepository = identityRepository;
        this.outboxRepository = outboxRepository;
    }

    /** 身份列表：控制台只读展示，含绑定与授权。 */
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(identityRepository.findAll().stream()
                .map(this::toView)
                .collect(Collectors.toList()));
    }

    /** 领域事件（outbox）列表：控制台展示事件留痕。 */
    @GetMapping("/events")
    public R<List<Map<String, Object>>> events() {
        return R.ok(java.util.stream.StreamSupport.stream(outboxRepository.findAll().spliterator(), false)
                .map(e -> Map.<String, Object>of(
                        "eventId", e.eventId(),
                        "aggregateId", e.aggregateId(),
                        "payload", e.payload(),
                        "occurredAt", e.occurredAt().toString()))
                .collect(Collectors.toList()));
    }

    private Map<String, Object> toView(Identity identity) {
        return Map.of(
                "identityId", identity.id(),
                "idType", identity.getIdType().name(),
                "name", identity.getName(),
                "mobile", identity.getMobile(),
                "orgId", identity.getOrgId() == null ? "" : identity.getOrgId(),
                "deptId", identity.getDeptId() == null ? "" : identity.getDeptId(),
                "status", identity.getStatus().name(),
                "bindings", identity.getBindings().stream()
                        .map(b -> Map.<String, Object>of(
                                "idpType", b.idpType(), "externalId", b.externalId()))
                        .collect(Collectors.toList()),
                "grants", identity.getGrants().stream()
                        .map(g -> Map.<String, Object>of(
                                "grantId", g.grantId(),
                                "dataScope", g.dataScope().name(),
                                "operations", g.operations(),
                                "purpose", g.purpose(),
                                "source", g.source() == null ? "" : g.source()))
                        .collect(Collectors.toList()));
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
    public R<Void> grantByApproval(@PathVariable("identityId") String identityId, @RequestBody Map<String, String> body) {
        applicationService.grantByApproval(identityId,
                AccessGrant.DataScope.valueOf(body.getOrDefault("scope", "TENANT")),
                body.getOrDefault("operations", "read"),
                body.getOrDefault("approvalId", "manual"));
        return R.ok(null);
    }

    /** 离职禁用 → 改 status + 发领域事件（outbox）。 */
    @PostMapping("/{identityId}/disable")
    public R<Void> disable(@PathVariable("identityId") String identityId) {
        applicationService.disableEmployee(identityId);
        return R.ok(null);
    }
}
