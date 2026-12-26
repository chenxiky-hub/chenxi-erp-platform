package cn.chenxiky.fulfillment.infrastructure.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * 库存域客户端：履约域调库存域接口（occupy/release/outbound）。
 * 服务账号经 iam 换 token（同采购/计划域模式）。
 */
@Component
public class InventoryClient {

    private final String baseUrl;
    private final String serviceAccount;
    private final String servicePassword;
    private final RestClient client = RestClient.create();
    private final ObjectMapper JSON = new ObjectMapper();
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    public InventoryClient(@Value("${inventory.base-url:http://localhost:18084}") String baseUrl,
                           @Value("${approval.service-account:13800000000}") String serviceAccount,
                           @Value("${approval.service-password:123456}") String servicePassword) {
        this.baseUrl = baseUrl;
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    /** 库存口径变更。action: occupy/release/outbound/unlock。失败返回错误信息，成功返回 null。 */
    public String changeQuota(String action, String skuCode, String warehouseId,
                              int qty, String refType, String refId) {
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("skuCode", skuCode);
            body.put("warehouseId", warehouseId);
            body.put("qty", qty);
            body.put("refType", refType);
            body.put("refId", refId);
            body.put("operator", "fulfillment-service");
            Map<String, Object> resp = client.post()
                    .uri(baseUrl + "/api/inventory/stock/" + action)
                    .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                return null;  // 成功
            }
            return resp == null ? "无响应" : String.valueOf(resp.get("message"));
        } catch (Exception e) {
            return "库存域调用失败：" + e.getMessage();
        }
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
