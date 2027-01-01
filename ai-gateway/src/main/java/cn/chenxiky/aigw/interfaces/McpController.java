package cn.chenxiky.aigw.interfaces;

import cn.chenxiky.aigw.application.McpTool;
import cn.chenxiky.aigw.infrastructure.client.DomainClient;
import cn.chenxiky.aigw.infrastructure.persistence.ToolCallEntity;
import cn.chenxiky.aigw.infrastructure.persistence.ToolCallMapper;
import cn.chenxiky.aigw.infrastructure.tools.BuiltinTools;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;

/**
 * MCP 协议端点（Agent 一等入口）：
 * - POST /api/mcp/tools/list  工具清单（name/description/schema/isWrite——LLM function calling）
 * - POST /api/mcp/tools/call  调用工具：读直接执行；写先走审批域 AGENT_ACTION HITL，
 *   返回 callStatus=PENDING + 审批单号；审批通过后由审批回调触发实际执行
 * - POST /api/mcp/tools/{callId}/approval-result  审批终态回写（审批域→网关，执行被批的写工具）
 * 全程调用留痕（tool_call 表）+ 成本计量。
 */
@RestController
@RequestMapping("/api/mcp")
public class McpController {

    private final BuiltinTools tools;
    private final DomainClient domain;
    private final ToolCallMapper callMapper;
    private final ObjectMapper JSON = new ObjectMapper();
    private final BigDecimal costPerCall;

    public McpController(BuiltinTools tools, DomainClient domain, ToolCallMapper callMapper,
                         @Value("${ai-gateway.cost.per-call:0.01}") BigDecimal costPerCall) {
        this.tools = tools;
        this.domain = domain;
        this.callMapper = callMapper;
        this.costPerCall = costPerCall;
    }

    private List<McpTool> allTools() {
        return List.of(
                tools.inventoryQueryStock(), tools.orderQuery(),
                tools.fulfillmentQueryOutbound(), tools.logisticsQueryShipment(),
                tools.financeQueryRecon(), tools.planningQueryReplenish(),
                tools.inventoryOccupy(), tools.orderCancel(), tools.financeReconcile());
    }

    /** 工具清单（LLM function calling 契约下发）。 */
    @PostMapping("/tools/list")
    @PreAuthorize("hasAuthority('PERM_mcp:tools:list') or hasAuthority('ROLE_ADMIN')")
    public Map<String, Object> listTools() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (McpTool t : allTools()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", t.name());
            m.put("description", t.description());
            m.put("inputSchema", t.inputSchema());
            m.put("isWrite", t.isWrite());
            list.add(m);
        }
        return Map.of("tools", list, "count", list.size());
    }

    /**
     * 工具调用：
     * 读 → 直接执行 + 留痕（EXECUTED）
     * 写 → 提交 AGENT_ACTION 审批（PENDING），审批通过后经 approval-result 执行
     */
    @PostMapping("/tools/call")
    @PreAuthorize("hasAuthority('PERM_mcp:tools:call') or hasAuthority('ROLE_ADMIN')")
    public Map<String, Object> callTool(@RequestBody Map<String, Object> body) {
        String toolName = String.valueOf(body.get("name"));
        String caller = String.valueOf(body.getOrDefault("caller", "agent-anonymous"));
        @SuppressWarnings("unchecked")
        Map<String, Object> arguments = (Map<String, Object>) body.getOrDefault("arguments", Map.of());

        McpTool tool = allTools().stream()
                .filter(t -> t.name().equals(toolName))
                .findFirst()
                .orElse(null);
        if (tool == null) {
            return Map.of("code", 404, "message", "未知工具：" + toolName);
        }

        long start = System.currentTimeMillis();
        if (!tool.isWrite()) {
            // ===== 只读：直接执行 =====
            try {
                Map<String, Object> result = tool.execute(arguments);
                saveCall(null, toolName, caller, arguments, "EXECUTED", result, null, null,
                        (int) (System.currentTimeMillis() - start));
                return Map.of("code", 0, "callStatus", "EXECUTED", "result", result);
            } catch (Exception e) {
                saveCall(null, toolName, caller, arguments, "FAILED", null, e.getMessage(), null,
                        (int) (System.currentTimeMillis() - start));
                return Map.of("code", 501, "message", "工具执行失败：" + e.getMessage());
            }
        }

        // ===== 写操作：强制 HITL（AGENT_ACTION 审批链）=====
        String callId = "tc-" + UUID.randomUUID();
        try {
            String summary = "Agent 调用写工具 " + toolName + "（" + JSON.writeValueAsString(arguments) + "）";
            Map<String, Object> approval = domain.submitApproval(callId, summary, 0);
            String ticketId = String.valueOf(approval.get("ticketId"));
            saveCall(callId, toolName, caller, arguments, "PENDING", null, null, ticketId, 0);
            return Map.of("code", 0, "callStatus", "PENDING",
                    "callId", callId,
                    "approvalTicketId", ticketId,
                    "message", "写操作已提交人工审批（AGENT_ACTION），审批通过后自动执行");
        } catch (Exception e) {
            saveCall(callId, toolName, caller, arguments, "FAILED", null, "审批提交失败：" + e.getMessage(), null, 0);
            return Map.of("code", 502, "message", "审批提交失败：" + e.getMessage());
        }
    }

    /**
     * 审批终态回写（审批域→网关）：approved=true 执行被批的写工具；false 标 REJECTED。
     * X-Internal-Token 服务间认证。
     */
    @PostMapping("/tools/{callId}/approval-result")
    public Map<String, Object> approvalResult(@PathVariable String callId,
                                              @RequestBody Map<String, Object> body,
                                              @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (token == null || !token.equals(internalToken)) {
            return Map.of("code", 401, "message", "内部调用未授权");
        }
        ToolCallEntity call = callMapper.selectById(callId);
        if (call == null) {
            return Map.of("code", 404, "message", "调用记录不存在：" + callId);
        }
        if (!"PENDING".equals(call.getCallStatus())) {
            return Map.of("code", 0, "callStatus", call.getCallStatus(), "message", "已处理（幂等）");
        }
        boolean approved = Boolean.parseBoolean(String.valueOf(body.getOrDefault("approved", "true")));
        if (!approved) {
            call.setCallStatus("REJECTED");
            call.setResult("人工审批驳回");
            callMapper.updateById(call);
            return Map.of("code", 0, "callStatus", "REJECTED");
        }
        // 审批通过：执行写工具
        long start = System.currentTimeMillis();
        try {
            McpTool tool = allTools().stream()
                    .filter(t -> t.name().equals(call.getToolName()))
                    .findFirst().orElseThrow();
            @SuppressWarnings("unchecked")
            Map<String, Object> arguments = JSON.readValue(call.getArguments(), Map.class);
            Map<String, Object> result = tool.execute(arguments);
            call.setCallStatus("EXECUTED");
            call.setResult(JSON.writeValueAsString(result));
            call.setLatencyMs((int) (System.currentTimeMillis() - start));
            callMapper.updateById(call);
            return Map.of("code", 0, "callStatus", "EXECUTED", "result", result);
        } catch (Exception e) {
            call.setCallStatus("FAILED");
            call.setErrorMessage("审批后执行失败：" + e.getMessage());
            callMapper.updateById(call);
            return Map.of("code", 501, "message", "执行失败：" + e.getMessage());
        }
    }

    /** 调用留痕查询（可观测）。 */
    @GetMapping("/calls")
    @PreAuthorize("hasAuthority('PERM_mcp:calls:list') or hasAuthority('ROLE_ADMIN')")
    public Map<String, Object> listCalls(@RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "20") int pageSize,
                                         @RequestParam(required = false) String toolName,
                                         @RequestParam(required = false) String callStatus) {
        var w = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ToolCallEntity>()
                .eq(toolName != null && !toolName.isBlank(), ToolCallEntity::getToolName, toolName)
                .eq(callStatus != null && !callStatus.isBlank(), ToolCallEntity::getCallStatus, callStatus)
                .orderByDesc(ToolCallEntity::getOccurredAt);
        var page = callMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNum, Math.min(pageSize, 100)), w);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ToolCallEntity c : page.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("callId", c.getCallId());
            m.put("toolName", c.getToolName());
            m.put("caller", c.getCaller());
            m.put("callStatus", c.getCallStatus());
            m.put("approvalTicketId", c.getApprovalTicketId());
            m.put("cost", c.getCost());
            m.put("latencyMs", c.getLatencyMs());
            m.put("occurredAt", c.getOccurredAt());
            rows.add(m);
        }
        return Map.of("rows", rows, "total", page.getTotal());
    }

    private void saveCall(String callId, String toolName, String caller, Map<String, Object> arguments,
                          String status, Map<String, Object> result, String error,
                          String ticketId, int latencyMs) {
        try {
            ToolCallEntity e = new ToolCallEntity();
            e.setCallId(callId != null ? callId : "tc-" + UUID.randomUUID());
            e.setToolName(toolName);
            e.setCaller(caller);
            e.setArguments(JSON.writeValueAsString(arguments == null ? Map.of() : arguments));
            e.setCallStatus(status);
            e.setResult(result == null ? null : JSON.writeValueAsString(result));
            e.setErrorMessage(error);
            e.setApprovalTicketId(ticketId);
            e.setCost(costPerCall);
            e.setLatencyMs(latencyMs);
            e.setOccurredAt(LocalDateTime.now(ZoneOffset.UTC));
            callMapper.insert(e);
        } catch (Exception ignored) { }
    }

    @Value("${internal.token:cxky-internal-2026}")
    private String internalToken;
}
