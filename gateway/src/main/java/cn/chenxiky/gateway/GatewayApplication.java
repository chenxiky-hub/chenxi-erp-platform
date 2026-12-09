package cn.chenxiky.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 网关骨架占位。真实目标是 Spring Cloud Gateway（方案 8.2）：
 * 业务流量路由 + QPS 限流 + 熔断 + 灰度；MCP 流量独立入口；
 * 统一验签后转发，Nacos 做注册与配置热更新。
 * 第一轮自包含验证先放着，不引入完整网关依赖。
 */
@SpringBootApplication
@RestController
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "note", "gateway skeleton");
    }
}
