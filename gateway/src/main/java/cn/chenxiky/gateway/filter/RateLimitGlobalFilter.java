package cn.chenxiky.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易 QPS 限流（按客户端 IP 的固定窗口计数），演示用。
 * 生产替换为 Spring Cloud Gateway 的 RedisRateLimiter + RequestRateLimiter，
 * 以支持分布式限流与滑动窗口。当前实现不依赖外部中间件，dev 可自包含验证。
 */
@Component
public class RateLimitGlobalFilter implements GlobalFilter, Ordered {

    private final int maxRequests;
    private final long windowMillis;
    private final Map<String, Window> counters = new ConcurrentHashMap<>();

    public RateLimitGlobalFilter(@Value("${gateway.rate-limit.max:100}") int maxRequests,
                                 @Value("${gateway.rate-limit.window-ms:1000}") long windowMillis) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String ip = exchange.getRequest().getRemoteAddress() == null
                ? "unknown" : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        long now = System.currentTimeMillis();
        Window w = counters.compute(ip, (k, old) -> {
            if (old == null || now - old.start >= windowMillis) return new Window(now, 1);
            return new Window(old.start, old.count + 1);
        });
        if (w.count > maxRequests) {
            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -200; // 早于 JWT 验签
    }

    private record Window(long start, int count) {}
}
