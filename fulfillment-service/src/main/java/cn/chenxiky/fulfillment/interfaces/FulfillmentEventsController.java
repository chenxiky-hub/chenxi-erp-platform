package cn.chenxiky.fulfillment.interfaces;

import cn.chenxiky.common.events.EventConsumerSupport;
import cn.chenxiky.fulfillment.application.FulfillmentApplicationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 履约域事件消费：订单已支付（order.paid）→ 自动建出库单 + 占用库存。
 * 幂等：createFromOrder 按 orderId 幂等（409 拒重放）；eventId 级幂等由基类保证。
 */
@Component
public class FulfillmentEventsController extends EventConsumerSupport {

    private final FulfillmentApplicationService fulfillmentApp;
    private final RestClient client = RestClient.create();
    private static final ObjectMapper JSON = new ObjectMapper();

    public FulfillmentEventsController(FulfillmentApplicationService fulfillmentApp) {
        this.fulfillmentApp = fulfillmentApp;
    }

    @Override
    protected String handle(String eventId, String payload) {
        try {
            JsonNode node = JSON.readTree(payload);
            String topic = node.path("topic").asText("");
            if ("order.paid".equals(topic)) {
                consumeOrderPaid(node);
            }
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    private void consumeOrderPaid(JsonNode node) {
        String orderId = node.path("orderId").asText();
        String scOrderNo = node.path("scOrderNo").asText();
        String platform = node.path("platform").asText();
        String shopId = node.path("shopId").asText();

        Map<String, Object> detail = fetchOrder(orderId);
        if (detail == null) {
            throw new IllegalStateException("订单详情拉取失败 orderId=" + orderId);
        }
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> lines = (List<Map<String, Object>>) detail.get("lines");
        if (lines == null || lines.isEmpty()) {
            throw new IllegalStateException("订单无行项 orderId=" + orderId);
        }
        List<Map<String, Object>> outLines = new ArrayList<>();
        for (Map<String, Object> l : lines) {
            Map<String, Object> ol = new LinkedHashMap<>();
            ol.put("skuCode", l.get("skuCode"));
            ol.put("qty", l.get("qty"));
            outLines.add(ol);
        }
        fulfillmentApp.createFromOrder(orderId, scOrderNo,
                shopId == null || shopId.isBlank() ? "shop-01" : shopId,
                platform == null || platform.isBlank() ? "EBAY" : platform,
                "wh-01", outLines);
        log.info("order.paid 消费成功：自动建出库单并占用库存 orderId={}", orderId);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fetchOrder(String orderId) {
        try {
            Map<String, Object> resp = client.get()
                    .uri("http://localhost:18086/api/order/" + orderId)
                    .headers(h -> {
                        String token = serviceToken();
                        if (token != null) h.setBearerAuth(token);
                    })
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                return (Map<String, Object>) resp.get("data");
            }
        } catch (Exception e) {
            log.warn("拉订单详情失败 orderId={}: {}", orderId, e.getMessage());
        }
        return null;
    }

    private volatile String cachedToken;
    private volatile long tokenExpireAt;

    @SuppressWarnings("unchecked")
    private String serviceToken() {
        long now = System.currentTimeMillis();
        if (cachedToken != null && now < tokenExpireAt) return cachedToken;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("username", "13800000000");
            body.put("password", "123456");
            Map<String, Object> resp = client.post()
                    .uri("http://localhost:18080/api/auth/login/password")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && Integer.valueOf(0).equals(resp.get("code"))) {
                Map<String, Object> data = (Map<String, Object>) resp.get("data");
                cachedToken = (String) data.get("token");
                tokenExpireAt = now + 50 * 60 * 1000L;
                return cachedToken;
            }
        } catch (Exception ignored) { }
        return null;
    }
}
