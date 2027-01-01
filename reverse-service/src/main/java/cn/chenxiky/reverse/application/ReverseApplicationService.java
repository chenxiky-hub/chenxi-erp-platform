package cn.chenxiky.reverse.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.reverse.domain.model.ReturnOrder;
import cn.chenxiky.reverse.domain.model.ReturnStatus;
import cn.chenxiky.reverse.domain.model.ReturnType;
import cn.chenxiky.reverse.domain.repository.ReverseRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 逆向应用服务：建单 → REVERSE 审批链 → 收货/退款/补发 → 关单。
 * 审批提交复用审批域（bizType=REVERSE，页面可配链路与前缀）；
 * 终态回写走 /approval-result（幂等：仅 OPEN 状态处理）。
 */
@Service
public class ReverseApplicationService {

    private final ReverseRepository repository;
    private final RestClient client = RestClient.create();
    private final String approvalBaseUrl;
    private final String iamBaseUrl;
    private final String serviceAccount;
    private final String servicePassword;

    /** 服务账号 token 缓存（50 分钟，过期重登）。 */
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    public ReverseApplicationService(ReverseRepository repository,
                                     @Value("${approval.base-url:http://localhost:18083}") String approvalBaseUrl,
                                     @Value("${iam.base-url:http://localhost:18080}") String iamBaseUrl,
                                     @Value("${approval.service-account:13800000000}") String serviceAccount,
                                     @Value("${approval.service-password:123456}") String servicePassword) {
        this.repository = repository;
        this.approvalBaseUrl = approvalBaseUrl;
        this.iamBaseUrl = iamBaseUrl;
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    // ===== 建单 =====

    @Transactional
    public ReturnOrder create(String type, String scOrderNo, String platform, String skuCode,
                              int qty, java.math.BigDecimal amount, String currency,
                              String reason, String remark) {
        ReturnType rt;
        try {
            rt = ReturnType.valueOf(type);
        } catch (Exception e) {
            throw new BizException(400, "未知逆向类型：" + type + "（RETURN_REFUND/REPLACE/REISSUE/CLAIM）");
        }
        String returnId = "rt-" + UUID.randomUUID();
        String returnNo = nextReturnNo();
        ReturnOrder order = new ReturnOrder(returnId, returnNo, rt, scOrderNo, platform,
                skuCode, qty, amount, currency, reason, remark);
        return repository.save(order);
    }

    private String nextReturnNo() {
        String ymd = java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));
        return "RT-" + ymd + String.format("%04d",
                java.util.concurrent.ThreadLocalRandom.current().nextInt(10000));
    }

    // ===== 审批链 =====

    /** 提交审批（REVERSE 链）：免审直接 APPROVED；建单等终态回写。 */
    @Transactional
    public ReturnOrder submit(String returnId, String operatorId) {
        ReturnOrder order = get(returnId);
        try {
            order.submit();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        Map<String, Object> result = submitToApproval(order, operatorId);
        if ("AUTO_APPROVED".equals(result.get("result"))) {
            order.approve("AUTO");
        }
        return repository.save(order);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> submitToApproval(ReturnOrder order, String operatorId) {
        try {
            String token = serviceToken();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("bizType", "REVERSE");
            body.put("bizId", order.getReturnId());
            body.put("bizNo", order.getReturnNo());
            body.put("amount", order.getAmount());
            body.put("currency", order.getCurrency());
            body.put("summary", "逆向单 " + order.getReturnNo() + "（" + order.getType()
                    + " SKU=" + order.getSkuCode() + " x" + order.getQty()
                    + " " + order.getAmount() + " " + order.getCurrency() + "）");
            Map<String, Object> resp = client.post()
                    .uri(approvalBaseUrl + "/api/approval/submit")
                    .headers(h -> { if (token != null) h.setBearerAuth(token); })
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                return (Map<String, Object>) resp.get("data");
            }
            throw new BizException(503, "审批域提交失败：" + (resp == null ? "无响应" : resp.get("message")));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(503, "审批域不可达：" + e.getMessage());
        }
    }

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
                serviceTokenExpireAt = now + 50 * 60 * 1000L;
                return serviceToken;
            }
        } catch (Exception ignored) { }
        return null;
    }

    /**
     * 审批终态回写（审批域/前端通知入口）：
     * approved → APPROVED；rejected → REJECTED。幂等：仅 OPEN 状态处理。
     */
    @Transactional
    public ReturnOrder onApprovalFinished(String returnId, boolean approved, String approvalId, String reason) {
        ReturnOrder order = get(returnId);
        if (order.getStatus() != ReturnStatus.OPEN) {
            return order; // 幂等
        }
        if (approved) {
            order.approve(approvalId == null || approvalId.isBlank() ? "APPROVAL-TICKET" : approvalId);
        } else {
            order.reject("REJECTED:" + (reason == null ? "" : reason));
        }
        return repository.save(order);
    }

    // ===== 状态机推进 =====

    @Transactional
    public ReturnOrder receive(String returnId, String trackingNo) {
        ReturnOrder order = get(returnId);
        try {
            order.receive(trackingNo);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    @Transactional
    public ReturnOrder refund(String returnId) {
        ReturnOrder order = get(returnId);
        try {
            order.refund();
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    @Transactional
    public ReturnOrder reship(String returnId, String reshipNo) {
        ReturnOrder order = get(returnId);
        try {
            order.reship(reshipNo);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    @Transactional
    public ReturnOrder close(String returnId, String remark) {
        ReturnOrder order = get(returnId);
        try {
            order.close(remark);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(order);
    }

    // ===== 查询 =====

    public ReturnOrder get(String returnId) {
        return repository.findById(returnId)
                .orElseThrow(() -> new BizException(404, "逆向单不存在：" + returnId));
    }

    public Map<String, Object> list(int pageNum, int pageSize, String status, String scOrderNo) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<ReturnOrder> rows = repository.findPage((num - 1) * size, size, status, scOrderNo);
        long total = repository.count(status, scOrderNo);
        return Map.of("rows", rows.stream().map(this::toView).toList(), "total", total);
    }

    // ===== 视图 =====

    public Map<String, Object> toView(ReturnOrder o) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("returnId", o.getReturnId());
        v.put("returnNo", o.getReturnNo());
        v.put("type", o.getType().name());
        v.put("scOrderNo", o.getScOrderNo());
        v.put("platform", o.getPlatform());
        v.put("skuCode", o.getSkuCode());
        v.put("qty", o.getQty());
        v.put("amount", o.getAmount().toPlainString());
        v.put("currency", o.getCurrency());
        v.put("reason", o.getReason() == null ? "" : o.getReason());
        v.put("status", o.getStatus().name());
        v.put("approvalId", o.getApprovalId() == null ? "" : o.getApprovalId());
        v.put("trackingNo", o.getTrackingNo() == null ? "" : o.getTrackingNo());
        v.put("reshipNo", o.getReshipNo() == null ? "" : o.getReshipNo());
        v.put("remark", o.getRemark() == null ? "" : o.getRemark());
        return v;
    }
}
