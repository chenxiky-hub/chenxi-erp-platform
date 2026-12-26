package cn.chenxiky.planning.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.planning.domain.model.ReplenishRequest;
import cn.chenxiky.planning.domain.model.ReplenishStatus;
import cn.chenxiky.planning.domain.repository.ReplenishRepository;
import cn.chenxiky.planning.infrastructure.persistence.OtbBudgetMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 备货需求应用服务：BI 算需求 → z 值补货 → OTB 卡控 → 多节点审批 → 补货需求事件。
 * 审批走公共审批域 REQUISITION 链（计划主管单级），回写推进状态。
 */
@Service
public class PlanningApplicationService {

    private final ReplenishRepository repository;
    private final ForecastService forecastService;
    private final OtbBudgetMapper otbMapper;
    private final String approvalBaseUrl;
    private final String serviceAccount;
    private final String servicePassword;
    private final RestClient client = RestClient.create();
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    public PlanningApplicationService(ReplenishRepository repository,
                                      ForecastService forecastService,
                                      OtbBudgetMapper otbMapper,
                                      @Value("${approval.base-url:http://localhost:18083}") String approvalBaseUrl,
                                      @Value("${approval.service-account:13800000000}") String serviceAccount,
                                      @Value("${approval.service-password:123456}") String servicePassword) {
        this.repository = repository;
        this.forecastService = forecastService;
        this.otbMapper = otbMapper;
        this.approvalBaseUrl = approvalBaseUrl;
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    // ===== 查询 =====

    public Map<String, Object> list(int pageNum, int pageSize, String status, String skuCode) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        ReplenishStatus st = status == null || status.isBlank() ? null : ReplenishStatus.of(status);
        List<ReplenishRequest> rows = repository.findPage((num - 1) * size, size, st, skuCode);
        long total = repository.count(st, skuCode);
        return Map.of("rows", rows.stream().map(this::toView).toList(),
                "total", total, "pageNum", num, "pageSize", size);
    }

    public ReplenishRequest get(String reqId) {
        return repository.findById(reqId)
                .orElseThrow(() -> new BizException(404, "备货需求不存在：" + reqId));
    }

    // ===== 创建（带预测快照）=====

    /**
     * 创建备货需求：调用方（BI/页面/Agent）传入销量窗口数据 + 库存水位快照，
     * 本域算预测 → z 值补货建议 → 预算估算，落 DRAFT 单。
     */
    @Transactional
    public ReplenishRequest create(String skuCode, String warehouseId,
                                   Map<String, Integer> salesByWindow,
                                   int currentAvailable, int reorderPoint,
                                   BigDecimal unitCost, BigDecimal zFactorOverride,
                                   String createdBy, String remark) {
        if (unitCost == null || unitCost.signum() <= 0) {
            throw new BizException(400, "单位成本必须大于 0（OTB 卡控依据）");
        }
        int forecastQty = forecastService.forecast(salesByWindow);
        BigDecimal z = zFactorOverride != null ? zFactorOverride
                : forecastService.paramOf("Z_DEFAULT");
        String reqId = "req-" + UUID.randomUUID();
        ReplenishRequest req = new ReplenishRequest(reqId, nextReqNo(), skuCode, warehouseId,
                forecastQty, z, currentAvailable, reorderPoint, unitCost, createdBy, remark);
        return repository.save(req);
    }

    /**
     * OTB 卡控 + 提交审批：原子扣预算（SQL 带余额校验防超扣）→ 审批域提交。
     * 审批域免审返回 AUTO_APPROVED 时直接推进。
     */
    @Transactional
    public ReplenishRequest submit(String reqId) {
        ReplenishRequest req = get(reqId);
        if (req.getStatus() != ReplenishStatus.DRAFT) {
            throw new BizException(409, "只有 DRAFT 状态可提交，当前：" + req.getStatus());
        }
        // ① OTB 原子扣减（余额不足返回 0 行）
        String period = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        int deducted = otbMapper.deductBudget(period, "ALL", req.getOtbBudget());
        if (deducted == 0) {
            throw new BizException(409, String.format(
                    "OTB 预算不足：本单需 %s，当期剩余额度不够（period=%s）",
                    req.getOtbBudget(), period));
        }
        req.checkOtb(BigDecimal.valueOf(Long.MAX_VALUE), BigDecimal.ZERO);  // 标记通过（真实校验在 SQL）
        // ② 审批域提交（REQUISITION 链）
        Map<String, Object> result = submitToApproval(req);
        String ticketId = String.valueOf(result.get("ticketId"));
        req.submit(ticketId);
        repository.save(req);
        // ③ 免审直接推进
        if ("AUTO_APPROVED".equals(result.get("result"))) {
            req.approve();
            return repository.save(req);
        }
        return req;
    }

    /** 审批回写（审批域终态事件消费入口）。 */
    @Transactional
    public ReplenishRequest onApprovalFinished(String reqId, boolean approved, String reason) {
        ReplenishRequest req = get(reqId);
        if (req.getStatus() != ReplenishStatus.SUBMITTED) {
            return req;  // 幂等
        }
        if (approved) {
            req.approve();   // 发布 ReplenishApprovedEvent → outbox → 采购域
        } else {
            req.reject(reason == null ? "" : reason);
            // 驳回回滚预算
            String period = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
            otbMapper.refundBudget(period, "ALL", req.getOtbBudget());
        }
        return repository.save(req);
    }

    /** 采购域下推 PO 完成回写。 */
    @Transactional
    public ReplenishRequest onConverted(String reqId, String poNo) {
        ReplenishRequest req = get(reqId);
        try {
            req.markConverted(poNo);
        } catch (IllegalStateException e) {
            throw new BizException(409, e.getMessage());
        }
        return repository.save(req);
    }

    // ===== 审批域调用（与采购域同模式：服务账号换 token）=====

    @SuppressWarnings("unchecked")
    private Map<String, Object> submitToApproval(ReplenishRequest req) {
        try {
            String token = serviceToken();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("bizType", "REQUISITION");
            body.put("bizId", req.getReqId());
            body.put("bizNo", req.getReqNo());
            body.put("amount", req.getOtbBudget());
            body.put("currency", "CNY");
            body.put("summary", String.format("备货需求 %s：SKU=%s 补 %d 件（预测 %d × z%s）",
                    req.getReqNo(), req.getSkuCode(), req.getTotalQty(),
                    req.getForecastQty(), req.getZFactor()));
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

    @SuppressWarnings("unchecked")
    private String serviceToken() {
        long now = System.currentTimeMillis();
        if (serviceToken != null && now < serviceTokenExpireAt) return serviceToken;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("username", serviceAccount);
            body.put("password", servicePassword);
            Map<String, Object> resp = client.post()
                    .uri("http://localhost:18080/api/auth/login/password")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                serviceToken = (String) data.get("token");
                Object exp = data.get("expiresIn");
                serviceTokenExpireAt = now + (exp == null ? 3600 : Long.parseLong(exp.toString())) * 1000L
                        - 10 * 60 * 1000L;  // 提前 10 分钟刷新
                return serviceToken;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private String nextReqNo() {
        return "REQ" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + String.valueOf(System.nanoTime() % 100000);
    }

    public Map<String, Object> toView(ReplenishRequest r) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("reqId", r.getReqId());
        v.put("reqNo", r.getReqNo());
        v.put("skuCode", r.getSkuCode());
        v.put("warehouseId", r.getWarehouseId());
        v.put("forecastQty", r.getForecastQty());
        v.put("zFactor", r.getZFactor());
        v.put("suggestedQty", r.getSuggestedQty());
        v.put("currentAvailable", r.getCurrentAvailable());
        v.put("reorderPoint", r.getReorderPoint());
        v.put("otbBudget", r.getOtbBudget());
        v.put("unitCost", r.getUnitCost());
        v.put("otbPassed", r.isOtbPassed());
        v.put("status", r.getStatus().name());
        v.put("totalQty", r.getTotalQty());
        v.put("remark", r.getRemark());
        return v;
    }
}
