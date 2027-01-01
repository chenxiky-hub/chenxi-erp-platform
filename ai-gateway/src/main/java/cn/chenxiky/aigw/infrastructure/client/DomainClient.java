package cn.chenxiky.aigw.infrastructure.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 业务域客户端：工具实现调各域接口（服务账号换 token）。
 */
@Component
public class DomainClient {

    private final Map<String, String> domainUrls;
    private final String serviceAccount;
    private final String servicePassword;
    private final RestClient client = RestClient.create();
    private volatile String cachedToken;
    private volatile long tokenExpireAt;

    public DomainClient(
            @Value("${domains.inventory:http://localhost:18084}") String inventory,
            @Value("${domains.planning:http://localhost:18085}") String planning,
            @Value("${domains.order:http://localhost:18086}") String order,
            @Value("${domains.fulfillment:http://localhost:18087}") String fulfillment,
            @Value("${domains.logistics:http://localhost:18088}") String logistics,
            @Value("${domains.finance:http://localhost:18089}") String finance,
            @Value("${service-account:13800000000}") String serviceAccount,
            @Value("${service-password:123456}") String servicePassword) {
        this.domainUrls = Map.of(
                "inventory", inventory, "planning", planning, "order", order,
                "fulfillment", fulfillment, "logistics", logistics, "finance", finance);
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    /** GET 业务域（自动携带服务 token），返回 data 或抛错。 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> get(String domain, String path) {
        Map<String, Object> resp = client.get()
                .uri(domainUrls.get(domain) + path)
                .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(Map.class);
        return unwrap(resp);
    }

    /** GET 返回列表（rows）。 */
    public List<Map<String, Object>> getList(String domain, String path) {
        Map<String, Object> data = get(domain, path);
        Object rows = data == null ? null : data.get("rows");
        return rows instanceof List ? (List<Map<String, Object>>) rows : List.of();
    }

    /** POST 业务域（写路径——只在 HITL 审批通过后由网关调用）。 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> post(String domain, String path, Map<String, Object> body) {
        Map<String, Object> resp = client.post()
                .uri(domainUrls.get(domain) + path)
                .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        return unwrap(resp);
    }

    /** 提交审批（AGENT_ACTION 链——写操作 HITL）。 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> submitApproval(String bizId, String summary, Object amount) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("bizType", "AGENT_ACTION");
        body.put("bizId", bizId);
        body.put("bizNo", bizId);
        body.put("amount", amount == null ? 0 : amount);
        body.put("currency", "CNY");
        body.put("summary", summary);
        Map<String, Object> resp = client.post()
                .uri(approvalUrl + "/api/approval/submit")
                .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);
        return unwrap(resp);
    }

    @Value("${approval.base-url:http://localhost:18083}")
    private String approvalUrl;

    @SuppressWarnings("unchecked")
    private Map<String, Object> unwrap(Map<String, Object> resp) {
        if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
            return (Map<String, Object>) resp.get("data");
        }
        throw new IllegalStateException(resp == null ? "业务域无响应" : String.valueOf(resp.get("message")));
    }

    @SuppressWarnings("unchecked")
    private String token() {
        long now = System.currentTimeMillis();
        if (cachedToken != null && now < tokenExpireAt) return cachedToken;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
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
                cachedToken = (String) data.get("token");
                Object exp = data.get("expiresIn");
                tokenExpireAt = now + (exp == null ? 3600 : Long.parseLong(exp.toString())) * 1000L
                        - 10 * 60 * 1000L;
                return cachedToken;
            }
        } catch (Exception ignored) { }
        return null;
    }
}
