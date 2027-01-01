package cn.chenxiky.aigw.infrastructure.tools;

import cn.chenxiky.aigw.application.McpTool;
import cn.chenxiky.aigw.infrastructure.client.DomainClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 内置工具集：批粒度、可溯源（方案 3 章：能力包成 MCP 工具）。
 * 读工具 6 个 + 写工具 3 个（写走 HITL）。
 */
@Component
public class BuiltinTools {

    private final DomainClient domain;

    public BuiltinTools(DomainClient domain) {
        this.domain = domain;
    }

    // ===== 读工具 =====

    public McpTool inventoryQueryStock() {
        return new McpTool() {
            @Override public String name() { return "inventory_query_stock"; }
            @Override public String description() { return "查库存台账：按 SKU/仓库过滤，返回四口径（可用/在途/占用/锁定）与低水位状态"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "skuCode", Map.of("type", "string", "description", "SKU 编码（可选过滤）"),
                        "pageSize", Map.of("type", "integer", "description", "返回条数（默认 20）")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                String sku = str(args, "skuCode");
                List<Map<String, Object>> rows = domain.getList("inventory",
                        "/api/inventory/stock?pageSize=" + intOr(args, "pageSize", 20)
                                + (sku == null ? "" : "&skuCode=" + sku));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    public McpTool orderQuery() {
        return new McpTool() {
            @Override public String name() { return "order_query"; }
            @Override public String description() { return "查订单（scOrderNo 统一主表）：按平台/清洗状态/关键字过滤"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "keyword", Map.of("type", "string", "description", "scOrderNo/平台单号/买家"),
                        "status", Map.of("type", "string", "description", "CREATED/PAID/CANCELLED")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                String kw = str(args, "keyword");
                String st = str(args, "status");
                List<Map<String, Object>> rows = domain.getList("order",
                        "/api/order/list?pageSize=20" + (kw == null ? "" : "&keyword=" + kw)
                                + (st == null ? "" : "&status=" + st));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    public McpTool fulfillmentQueryOutbound() {
        return new McpTool() {
            @Override public String name() { return "fulfillment_query_outbound"; }
            @Override public String description() { return "查出库单：状态机（ALLOCATED/PICKING/PICKED/SHIPPED）与 trackingNo"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "keyword", Map.of("type", "string", "description", "出库单号/scOrderNo/trackingNo")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                String kw = str(args, "keyword");
                List<Map<String, Object>> rows = domain.getList("fulfillment",
                        "/api/fulfillment/outbound/list?pageSize=20" + (kw == null ? "" : "&keyword=" + kw));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    public McpTool logisticsQueryShipment() {
        return new McpTool() {
            @Override public String name() { return "logistics_query_shipment"; }
            @Override public String description() { return "查运单：轨迹状态/运费三段/异常信息"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "keyword", Map.of("type", "string", "description", "运单号/trackingNo/出库单号")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                String kw = str(args, "keyword");
                List<Map<String, Object>> rows = domain.getList("logistics",
                        "/api/logistics/shipment/list?pageSize=20" + (kw == null ? "" : "&keyword=" + kw));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    public McpTool financeQueryRecon() {
        return new McpTool() {
            @Override public String name() { return "finance_query_recon"; }
            @Override public String description() { return "查三单核对结果：一致/不一致与差异归类"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "reconStatus", Map.of("type", "integer", "description", "1 一致 / 2 不一致")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                Object rs = args.get("reconStatus");
                List<Map<String, Object>> rows = domain.getList("finance",
                        "/api/finance/recon/list?pageSize=20" + (rs == null ? "" : "&reconStatus=" + rs));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    public McpTool planningQueryReplenish() {
        return new McpTool() {
            @Override public String name() { return "planning_query_replenish"; }
            @Override public String description() { return "查备货需求单：预测/建议量/OTB 状态"; }
            @Override public boolean isWrite() { return false; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "properties", Map.of(
                        "skuCode", Map.of("type", "string", "description", "SKU 过滤")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                String sku = str(args, "skuCode");
                List<Map<String, Object>> rows = domain.getList("planning",
                        "/api/planning/req/list?pageSize=20" + (sku == null ? "" : "&skuCode=" + sku));
                return Map.of("tool", name(), "rows", rows, "count", rows.size());
            }
        };
    }

    // ===== 写工具（HITL——execute 只会在审批通过后被网关调用）=====

    public McpTool inventoryOccupy() {
        return new McpTool() {
            @Override public String name() { return "inventory_occupy"; }
            @Override public String description() { return "【写·需人审】占用库存（订单分配）：可用→占用"; }
            @Override public boolean isWrite() { return true; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "required", List.of("skuCode", "warehouseId", "qty"),
                        "properties", Map.of(
                        "skuCode", Map.of("type", "string"),
                        "warehouseId", Map.of("type", "string"),
                        "qty", Map.of("type", "integer"),
                        "refId", Map.of("type", "string", "description", "幂等键（关联单号）")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                Map<String, Object> body = new java.util.LinkedHashMap<>();
                body.put("skuCode", str(args, "skuCode"));
                body.put("warehouseId", str(args, "warehouseId"));
                body.put("qty", intOr(args, "qty", 0));
                body.put("refType", "AGENT");
                body.put("refId", strOr(args, "refId", "AGENT-" + System.currentTimeMillis()));
                body.put("operator", "ai-gateway");
                Map<String, Object> data = domain.post("inventory", "/api/inventory/stock/occupy", body);
                return Map.of("tool", name(), "result", data);
            }
        };
    }

    public McpTool orderCancel() {
        return new McpTool() {
            @Override public String name() { return "order_cancel"; }
            @Override public String description() { return "【写·需人审】取消订单（发取消事件→履约释放占用）"; }
            @Override public boolean isWrite() { return true; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "required", List.of("orderId"),
                        "properties", Map.of(
                        "orderId", Map.of("type", "string"),
                        "reason", Map.of("type", "string")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                Map<String, Object> data = domain.post("order",
                        "/api/order/" + str(args, "orderId") + "/cancel",
                        Map.of("reason", strOr(args, "reason", "Agent 取消")));
                return Map.of("tool", name(), "result", data);
            }
        };
    }

    public McpTool financeReconcile() {
        return new McpTool() {
            @Override public String name() { return "finance_reconcile"; }
            @Override public String description() { return "【写·需人审】发起三单核对（按 scOrderNo）"; }
            @Override public boolean isWrite() { return true; }
            @Override public Map<String, Object> inputSchema() {
                return Map.of("type", "object", "required", List.of("scOrderNo", "platform"),
                        "properties", Map.of(
                        "scOrderNo", Map.of("type", "string"),
                        "platform", Map.of("type", "string"),
                        "trackingNo", Map.of("type", "string")));
            }
            @Override public Map<String, Object> execute(Map<String, Object> args) {
                Map<String, Object> body = new java.util.LinkedHashMap<>();
                body.put("scOrderNo", str(args, "scOrderNo"));
                body.put("platform", str(args, "platform"));
                body.put("trackingNo", str(args, "trackingNo"));
                Map<String, Object> data = domain.post("finance", "/api/finance/reconcile", body);
                return Map.of("tool", name(), "result", data);
            }
        };
    }

    private static String str(Map<String, Object> args, String key) {
        Object v = args.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static String strOr(Map<String, Object> args, String key, String def) {
        String v = str(args, key);
        return v == null || v.isBlank() ? def : v;
    }

    private static int intOr(Map<String, Object> args, String key, int def) {
        Object v = args.get(key);
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
