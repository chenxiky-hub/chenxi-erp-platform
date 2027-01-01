package cn.chenxiky.aigw.application;

import java.util.Map;

/**
 * MCP 工具契约（标准工具定义——方案：域服务通过标准契约暴露能力）。
 * 只读工具直接执行；写工具强制走 HITL 审批（AGENT_ACTION 链）。
 */
public interface McpTool {

    /** 工具名（Agent 调用句柄，如 inventory_query_stock）。 */
    String name();

    /** 工具描述（LLM function calling 的 description）。 */
    String description();

    /** 参数 JSON Schema（简化为字段说明，供 tools/list 下发）。 */
    Map<String, Object> inputSchema();

    /** 是否写操作（true = 强制 HITL 人审后才能执行）。 */
    boolean isWrite();

    /**
     * 执行工具（入参 → 出参）。写工具只在审批通过后被调用。
     * @return 出参（将序列化为 JSON 返回 Agent）
     */
    Map<String, Object> execute(Map<String, Object> arguments);
}
