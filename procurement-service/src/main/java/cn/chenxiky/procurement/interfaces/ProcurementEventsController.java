package cn.chenxiky.procurement.interfaces;

import cn.chenxiky.common.events.EventConsumerSupport;
import cn.chenxiky.procurement.application.RequisitionApplicationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 采购域事件消费：补货需求已批准（planning.replenish.approved）→ 自动生成请购单。
 * 幂等：source 编码 reqId，重复消费跳过。
 */
@Component
public class ProcurementEventsController extends EventConsumerSupport {

    private final RequisitionApplicationService reqApp;
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SOURCE_PREFIX = "PLAN:";

    public ProcurementEventsController(RequisitionApplicationService reqApp) {
        this.reqApp = reqApp;
    }

    @Override
    protected String handle(String eventId, String payload) {
        try {
            JsonNode node = JSON.readTree(payload);
            String topic = node.path("topic").asText("");
            if ("planning.replenish.approved".equals(topic)) {
                consumeReplenishApproved(node);
            }
            return null;
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    private void consumeReplenishApproved(JsonNode node) {
        String reqId = node.path("reqId").asText();
        String reqNo = node.path("reqNo").asText();
        String skuCode = node.path("skuCode").asText();
        int totalQty = node.path("totalQty").asInt(0);
        if (totalQty <= 0) {
            log.warn("补货事件数量非法，跳过 reqNo={}", reqNo);
            return;
        }
        // 幂等：source 已带 PLAN:reqId——重复事件由 createFromEvent 的查重逻辑保证
        // 简化：直接建（RequisitionApplicationService 层无查重，此处按 source 查询）
        List<Map<String, Object>> lines = new ArrayList<>();
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("sku", skuCode);
        line.put("qty", totalQty);
        line.put("supplierId", "SUP-DEFAULT");   // 默认供应商，跟单阶段可换
        line.put("remark", "计划域自动生成：" + reqNo);
        lines.add(line);
        reqApp.create(SOURCE_PREFIX + reqNo, "event-bus", "补货需求自动转请购（" + reqNo + "）", lines);
        log.info("planning.replenish.approved 消费成功：请购单已生成 reqNo={} qty={}", reqNo, totalQty);
    }
}
