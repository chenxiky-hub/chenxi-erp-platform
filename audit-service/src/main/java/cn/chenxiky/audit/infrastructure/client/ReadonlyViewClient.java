package cn.chenxiky.audit.infrastructure.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * 只读视图客户端：审计域拉各业务域公开的只读数据。
 * 设计红线（方案 8.5）：审计走独立只读通道（接口拉数），不进业务库。
 * 全部 GET 只读——审计域不向业务域写任何数据。
 */
@Component
public class ReadonlyViewClient {

    private final Map<String, String> domainBaseUrls;
    private final String serviceAccount;
    private final String servicePassword;
    private final RestClient client = RestClient.create();
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    public ReadonlyViewClient(
            @Value("${audit.domains.inventory:http://localhost:18084}") String inventoryUrl,
            @Value("${audit.domains.planning:http://localhost:18085}") String planningUrl,
            @Value("${audit.domains.order:http://localhost:18086}") String orderUrl,
            @Value("${audit.domains.fulfillment:http://localhost:18087}") String fulfillmentUrl,
            @Value("${audit.domains.logistics:http://localhost:18088}") String logisticsUrl,
            @Value("${audit.domains.finance:http://localhost:18089}") String financeUrl,
            @Value("${approval.service-account:13800000000}") String serviceAccount,
            @Value("${approval.service-password:123456}") String servicePassword) {
        this.domainBaseUrls = Map.of(
                "inventory", inventoryUrl,
                "planning", planningUrl,
                "order", orderUrl,
                "fulfillment", fulfillmentUrl,
                "logistics", logisticsUrl,
                "finance", financeUrl);
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    /** 各域只读列表端点（域名 → 路径）。 */
    private static final Map<String, String> LIST_PATHS = Map.of(
            "inventory", "/api/inventory/stock?pageSize=100",
            "planning", "/api/planning/req/list?pageSize=100",
            "order", "/api/order/list?pageSize=100",
            "fulfillment", "/api/fulfillment/outbound/list?pageSize=100",
            "logistics", "/api/logistics/shipment/list?pageSize=100",
            "finance", "/api/finance/recon/list?pageSize=100",
            "finance-payment", "/api/finance/payment/list?pageSize=100");

    /**
     * 拉某域只读视图（rows + total）。
     * 返回 null 表示域不可达（调用方记入留痕）。
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> fetchView(String domain, String subView) {
        String key = subView == null || subView.isBlank() ? domain : domain + "-" + subView;
        String path = LIST_PATHS.get(key);
        String baseUrl = domainBaseUrls.get(domain);
        if (path == null || baseUrl == null) {
            throw new IllegalArgumentException("未知审计域视图：" + key);
        }
        try {
            Map<String, Object> resp = client.get()
                    .uri(baseUrl + path)
                    .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                return (Map<String, Object>) resp.get("data");
            }
            return null;
        } catch (Exception e) {
            return null;  // 域不可达——审计侧记"不可达"，不阻断
        }
    }

    /** 审计域可访问的域列表。 */
    public java.util.Set<String> availableDomains() {
        return domainBaseUrls.keySet();
    }

    @SuppressWarnings("unchecked")
    private String token() {
        long now = System.currentTimeMillis();
        if (serviceToken != null && now < serviceTokenExpireAt) return serviceToken;
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("username", serviceAccount);
            body.put("password", servicePassword);
            Map<String, Object> resp = client.post()
                    .uri("http://localhost:18080/api/auth/login/password")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                serviceToken = (String) data.get("token");
                Object exp = data.get("expiresIn");
                serviceTokenExpireAt = now + (exp == null ? 3600 : Long.parseLong(exp.toString())) * 1000L
                        - 10 * 60 * 1000L;
                return serviceToken;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
