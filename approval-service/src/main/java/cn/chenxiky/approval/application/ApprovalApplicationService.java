package cn.chenxiky.approval.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.approval.config.ApprovalTierProperties;
import cn.chenxiky.approval.domain.model.ApprovalFlowConfig;
import cn.chenxiky.approval.domain.model.ApprovalNode;
import cn.chenxiky.approval.domain.model.ApprovalTicket;
import cn.chenxiky.approval.domain.repository.ApprovalFlowConfigRepository;
import cn.chenxiky.approval.domain.repository.ApprovalTicketRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 审批应用服务：金额分档路由 + 审批链编排。
 *
 * <p>金额分档（电商惯例，application.yml tiers 可调）：
 * - ≤1000：免审（不建单，直接返回 AUTO_APPROVED）
 * - ≤50000：manager 一级
 * - >50000：manager + director 双级
 *
 * <p>操作人角色从 iam 查询（/api/roles/by-identity/{id}）。
 */
@Service
public class ApprovalApplicationService {

    private final ApprovalTicketRepository repository;
    private final ApprovalFlowConfigRepository flowConfigRepository;
    private final RestClient client = RestClient.create();
    private final String iamBaseUrl;
    private final ApprovalTierProperties tierProperties;
    private final String serviceAccount;
    private final String servicePassword;

    public ApprovalApplicationService(ApprovalTicketRepository repository,
                                      ApprovalFlowConfigRepository flowConfigRepository,
                                      @Value("${iam.base-url:http://localhost:18080}") String iamBaseUrl,
                                      ApprovalTierProperties tierProperties,
                                      @Value("${iam.service-account:13800000000}") String serviceAccount,
                                      @Value("${iam.service-password:123456}") String servicePassword) {
        this.repository = repository;
        this.flowConfigRepository = flowConfigRepository;
        this.iamBaseUrl = iamBaseUrl;
        this.tierProperties = tierProperties;
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    // ===== 提交（分档路由） =====

    /**
     * 提交审批：按金额分档决定审批链。
     * 返回 AUTO_APPROVED（免审）或创建的审批单。
     */
    @Transactional
    public Map<String, Object> submit(String bizType, String bizId, String bizNo,
                                       BigDecimal amount, String currency,
                                       String submitterId, String summary) {
        // 配置优先级：DB（页面配置，即时生效）> yml（代码默认）
        List<String> chain = resolveChain(bizType, amount);
        if (chain.isEmpty()) {
            // 免审：不建单（业务方凭 AUTO_APPROVED 直接放行）
            return Map.of("result", "AUTO_APPROVED", "ticketId", "", "chain", List.of());
        }
        // 已有有效单不可重复提交
        repository.findActiveByBiz(bizType, bizId).ifPresent(existing -> {
            throw new BizException(409, "该业务单已有待审批单：" + existing.getTicketId());
        });
        List<ApprovalNode> nodes = new ArrayList<>();
        for (int i = 0; i < chain.size(); i++) {
            nodes.add(new ApprovalNode(i, chain.get(i)));
        }
        ApprovalTicket ticket = new ApprovalTicket("tick-" + UUID.randomUUID(),
                bizType, bizId, bizNo, amount, currency, submitterId, summary, nodes);
        repository.save(ticket);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("result", "TICKET_CREATED");
        result.put("ticketId", ticket.getTicketId());
        result.put("ticketNo", nextTicketNo(bizType));
        result.put("chain", chain);
        return result;
    }

    /** 配置解析：DB 优先（页面配置），回落 yml。 */
    private List<String> resolveChain(String bizType, BigDecimal amount) {
        var dbConfig = flowConfigRepository.findByBizType(bizType)
                .filter(ApprovalFlowConfig::isEnabled);
        if (dbConfig.isPresent()) {
            return dbConfig.get().chainOf(amount);
        }
        return tierProperties.chainOf(bizType, amount);
    }

    private String prefixOf(String bizType) {
        var dbConfig = flowConfigRepository.findByBizType(bizType)
                .filter(ApprovalFlowConfig::isEnabled);
        if (dbConfig.isPresent()) return dbConfig.get().getTicketPrefix();
        return tierProperties.prefixOf(bizType);
    }

    /** 审批号：按业务可配前缀（APPR-PO-xxx / APPR-REQ-xxx…）+ 日期序号。 */
    private String nextTicketNo(String bizType) {
        String prefix = prefixOf(bizType);
        String ymd = java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        return prefix + "-" + ymd + String.format("%04d",
                java.util.concurrent.ThreadLocalRandom.current().nextInt(10000));
    }

    // ===== 审批操作 =====

    @Transactional
    public ApprovalTicket act(String ticketId, String operatorId, boolean approve, String comment) {
        ApprovalTicket ticket = get(ticketId);
        Set<String> roles = queryRoles(operatorId);
        try {
            ticket.act(operatorId, roles, approve, comment);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(ticket);
    }

    @Transactional
    public ApprovalTicket cancel(String ticketId, String operatorId) {
        ApprovalTicket ticket = get(ticketId);
        try {
            ticket.cancel(operatorId);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(ticket);
    }

    // ===== 查询 =====

    public ApprovalTicket get(String ticketId) {
        return repository.findById(ticketId)
                .orElseThrow(() -> new BizException(404, "审批单不存在：" + ticketId));
    }

    /** 我的待办（当前节点角色命中我的角色）。 */
    public Map<String, Object> myPending(String identityId, int pageNum, int pageSize) {
        Set<String> roles = queryRoles(identityId);
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<ApprovalTicket> rows = repository.findPendingByRoles(roles, (num - 1) * size, size);
        long total = repository.countPendingByRoles(roles);
        return Map.of("rows", rows.stream().map(t -> toView(t, roles)).toList(),
                "total", total, "myRoles", roles);
    }

    public Map<String, Object> list(int pageNum, int pageSize, String status, String bizType) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<ApprovalTicket> rows = repository.findPage((num - 1) * size, size, status, bizType);
        long total = repository.count(status, bizType);
        return Map.of("rows", rows.stream().map(t -> toView(t, null)).toList(), "total", total);
    }

    // ===== IAM 角色查询 =====

    /** 服务间 token 缓存（短期复用，过期重登）。 */
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    private String serviceToken() {
        long now = System.currentTimeMillis();
        if (serviceToken != null && now < serviceTokenExpireAt) return serviceToken;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("username", serviceAccount);
            body.put("password", servicePassword);
            Map<String, Object> resp = client.post()
                    .uri(iamBaseUrl + "/api/auth/login/password")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                serviceToken = (String) data.get("token");
                // 提前 5 分钟过期重取
                serviceTokenExpireAt = now + 50 * 60 * 1000L;
                return serviceToken;
            }
        } catch (Exception ignored) { }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Set<String> queryRoles(String identityId) {
        if (identityId == null || identityId.isBlank()) return Set.of();
        try {
            String token = serviceToken();
            Map<String, Object> resp = client.get()
                    .uri(iamBaseUrl + "/api/roles/by-identity/" + identityId)
                    .headers(h -> { if (token != null) h.setBearerAuth(token); })
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                List<Map<String, Object>> data = (List<Map<String, Object>>) resp.get("data");
                if (data == null) return Set.of();
                Set<String> roles = new java.util.HashSet<>();
                for (Map<String, Object> role : data) {
                    Object code = role.get("roleCode");
                    if (code != null) roles.add(String.valueOf(code));
                }
                return roles;
            }
            return Set.of();
        } catch (Exception e) {
            throw new BizException(503, "角色查询失败（IAM 不可达）：" + e.getMessage());
        }
    }

    // ===== 视图 =====

    public Map<String, Object> toView(ApprovalTicket t, Set<String> viewerRoles) {
        Map<String, Object> v = new LinkedHashMap<String, Object>();
        v.put("ticketId", t.getTicketId());
        v.put("bizType", t.getBizType());
        v.put("bizId", t.getBizId());
        v.put("bizNo", t.getBizNo());
        v.put("amount", t.getAmount() == null ? "0" : t.getAmount().toPlainString());
        v.put("currency", t.getCurrency());
        v.put("submitterId", t.getSubmitterId() == null ? "" : t.getSubmitterId());
        v.put("summary", t.getSummary() == null ? "" : t.getSummary());
        v.put("status", t.getStatus().name());
        v.put("nodeIndex", t.getNodeIndex());
        ApprovalNode current = t.currentNode();
        v.put("currentRole", current == null ? "" : current.getRequiredRole());
        v.put("canAct", current != null && viewerRoles != null
                && viewerRoles.contains(current.getRequiredRole()));
        v.put("nodes", t.getNodes().stream().map(n -> {
            Map<String, Object> nv = new LinkedHashMap<String, Object>();
            nv.put("seq", n.getSeq());
            nv.put("requiredRole", n.getRequiredRole());
            nv.put("approverId", n.getApproverId() == null ? "" : n.getApproverId());
            nv.put("action", n.getAction() == null ? "" : n.getAction().name());
            nv.put("comment", n.getComment() == null ? "" : n.getComment());
            return nv;
        }).toList());
        return v;
    }

    // ===== 流程配置管理（页面配置化） =====

    public List<Map<String, Object>> listFlowConfigs() {
        return flowConfigRepository.findAll().stream().map(this::configView).toList();
    }

    /** 保存（新增或更新）：页面编辑器提交，即时生效。 */
    @Transactional
    public Map<String, Object> saveFlowConfig(String bizType, String bizName, String ticketPrefix,
                                              List<Map<String, Object>> tiers,
                                              boolean enabled, String remark, String updatedBy) {
        List<ApprovalFlowConfig.Tier> parsed = new java.util.ArrayList<>();
        for (Map<String, Object> t : tiers) {
            ApprovalFlowConfig.Tier tier = new ApprovalFlowConfig.Tier();
            tier.maxAmount = new BigDecimal(String.valueOf(t.getOrDefault("maxAmount", "999999999"))).doubleValue();
            @SuppressWarnings("unchecked")
            List<String> chain = (List<String>) t.getOrDefault("chain", List.of());
            tier.chain = new java.util.ArrayList<>(chain);
            parsed.add(tier);
        }
        ApprovalFlowConfig config = flowConfigRepository.findByBizType(bizType)
                .orElseGet(() -> new ApprovalFlowConfig("afc-" + bizType.toLowerCase(), bizType,
                        bizName, ticketPrefix, enabled, remark));
        try {
            config.update(bizName, ticketPrefix, parsed, enabled, remark, updatedBy);
        } catch (IllegalArgumentException e) {
            throw new BizException(400, e.getMessage());
        }
        flowConfigRepository.save(config);
        return configView(config);
    }

    private Map<String, Object> configView(ApprovalFlowConfig c) {
        Map<String, Object> v = new LinkedHashMap<String, Object>();
        v.put("configId", c.getConfigId());
        v.put("bizType", c.getBizType());
        v.put("bizName", c.getBizName());
        v.put("ticketPrefix", c.getTicketPrefix());
        v.put("enabled", c.isEnabled());
        v.put("remark", c.getRemark() == null ? "" : c.getRemark());
        v.put("updatedBy", c.getUpdatedBy() == null ? "" : c.getUpdatedBy());
        v.put("tiers", c.getTiers().stream().map(t -> Map.<String, Object>of(
                "maxAmount", t.maxAmount,
                "chain", t.chain)).toList());
        return v;
    }
}