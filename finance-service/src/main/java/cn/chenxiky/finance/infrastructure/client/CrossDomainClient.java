package cn.chenxiky.finance.infrastructure.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 跨域拉数客户端（三单核对用）：
 * - 交易域 /api/order/{id} → 订单总额
 * - 物流域按 trackingNo → 实际运费
 * 服务账号经 iam 换 token（各域统一模式）。
 */
@Component
public class CrossDomainClient {

    private final String orderBaseUrl;
    private final String logisticsBaseUrl;
    private final String serviceAccount;
    private final String servicePassword;
    private final RestClient client = RestClient.create();
    private volatile String serviceToken;
    private volatile long serviceTokenExpireAt = 0;

    public CrossDomainClient(@Value("${order.base-url:http://localhost:18086}") String orderBaseUrl,
                             @Value("${logistics.base-url:http://localhost:18088}") String logisticsBaseUrl,
                             @Value("${approval.service-account:13800000000}") String serviceAccount,
                             @Value("${approval.service-password:123456}") String servicePassword) {
        this.orderBaseUrl = orderBaseUrl;
        this.logisticsBaseUrl = logisticsBaseUrl;
        this.serviceAccount = serviceAccount;
        this.servicePassword = servicePassword;
    }

    /** 拉订单（交易域）总额；查无此单返回 null。 */
    public BigDecimal fetchOrderAmount(String scOrderNo) {
        try {
            Map<String, Object> resp = get(orderBaseUrl + "/api/order/list?keyword=" + scOrderNo);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                @SuppressWarnings("unchecked")
                java.util.List<Map<String, Object>> rows =
                        (java.util.List<Map<String, Object>>) data.get("rows");
                if (rows != null && !rows.isEmpty()) {
                    Object amt = rows.get(0).get("totalAmount");
                    return amt == null ? null : new BigDecimal(String.valueOf(amt));
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /** 拉运单实际运费（物流域，按 trackingNo）；无运单或无实际费返回 null。 */
    public BigDecimal fetchLogisticsFee(String trackingNo) {
        try {
            Map<String, Object> resp = get(logisticsBaseUrl + "/api/logistics/shipment/tracking/" + trackingNo);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                @SuppressWarnings("unchecked")
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                @SuppressWarnings("unchecked")
                Map<String, Object> fees = (Map<String, Object>) data.get("fees");
                if (fees != null && fees.get("actual") != null) {
                    return new BigDecimal(String.valueOf(fees.get("actual")));
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> get(String uri) {
        return client.get()
                .uri(uri)
                .headers(h -> { String t = token(); if (t != null) h.setBearerAuth(t); })
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(Map.class);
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
