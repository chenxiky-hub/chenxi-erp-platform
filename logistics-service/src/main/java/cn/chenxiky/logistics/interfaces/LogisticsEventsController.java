package cn.chenxiky.logistics.interfaces;

import cn.chenxiky.common.events.EventConsumerSupport;
import cn.chenxiky.logistics.application.LogisticsApplicationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * 物流域事件消费：已出库（fulfillment.shipped，带 trackingNo）→ 自动建运单。
 * 幂等：createFromShipped 按 outboundNo/trackingNo 双重幂等。
 */
@Component
public class LogisticsEventsController extends EventConsumerSupport {

    private final LogisticsApplicationService logisticsApp;
    private static final ObjectMapper JSON = new ObjectMapper();

    public LogisticsEventsController(LogisticsApplicationService logisticsApp) {
        this.logisticsApp = logisticsApp;
    }

    @Override
    protected String handle(String eventId, String payload) {
        try {
            JsonNode node = JSON.readTree(payload);
            String topic = node.path("topic").asText("");
            if ("fulfillment.shipped".equals(topic)) {
                String outboundNo = node.path("outboundNo").asText();
                String trackingNo = node.path("trackingNo").asText();
                String scOrderNo = node.path("scOrderNo").asText(null);
                String warehouseId = node.path("warehouseId").asText("wh-01");
                // 默认承运商（真实场景按目的国/仓库选商）
                logisticsApp.createFromShipped(outboundNo, trackingNo, scOrderNo,
                        warehouseId, "US", "UPS", "STANDARD", "事件总线自动接单");
                log.info("fulfillment.shipped 消费成功：自动建运单 outboundNo={} trackingNo={}",
                        outboundNo, trackingNo);
            }
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }
}
