package cn.chenxiky.approval.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.approval.config.ApprovalTierProperties;
import cn.chenxiky.approval.domain.model.ApprovalNode;
import cn.chenxiky.approval.domain.model.ApprovalTicket;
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
    private final RestClient client = RestClient.create();
    private final String iamBaseUrl;
    private final List<ApprovalTierProperties.Tier> tiers;
    private final String serviceAccount;
    private final String servicePassword;

    public ApprovalApplicationService(ApprovalTicketRepository repository,
                                      @Value("${iam.base-url:http://localhost:18080}") String iamBaseUrl,
                                      ApprovalTierProperties tierProperties,
                                      @Value("${iam.service-account:13800000000}") String serviceAccount,
                                      @Value("${iam.service-password:123456}") String servicePassword) {
        this.repository = repository;
        this.iamBaseUrl = iamBaseUrl;
        this.tiers = tierProperties.getTiers();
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
        List<String> chain = resolveChain(amount);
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
        result.put("chain", chain);
        return result;
    }

    /** 金额分档解析（tiers 按金额升序，首个 maxAmount ≥ amount 的档位生效）。 */
    private List<String> resolveChain(BigDecimal amount) {
        if (amount == null) amount = BigDecimal.ZERO;
        for (ApprovalTierProperties.Tier tier : tiers) {
            if (amount.compareTo(BigDecimal.valueOf(tier.getMaxAmount())) <= 0) {
                return tier.getChain();
            }
        }
        return List.of("manager", "director");  // 兜底：超上限走双级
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
}
