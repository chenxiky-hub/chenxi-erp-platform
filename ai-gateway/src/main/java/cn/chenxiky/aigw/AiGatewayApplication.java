package cn.chenxiky.aigw;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

/**
 * AI 能力层服务入口（18091）：MCP 工具网关。
 * 方案：Agent 是一等入口不是外挂——域服务通过标准工具契约暴露能力，
 * 写操作强制 HITL 人审（AGENT_ACTION 审批链），全程调用留痕 + 成本计量。
 */
@SpringBootApplication
@ComponentScan(basePackages = {"cn.chenxiky.aigw", "cn.chenxiky.common"})
public class AiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiGatewayApplication.class, args);
    }
}
