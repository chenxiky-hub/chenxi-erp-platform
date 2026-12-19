package cn.chenxiky.gateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.util.List;
import java.util.Set;

/**
 * 网关统一 JWT 验签（PDP/PEP 分离里的 PEP 前置）。
 * 放行登录与白名单路径，其余请求验签后把 identity_id 透传给下游。
 * 与 iam-service 共享 jwt.secret / jwt.issuer 配置。
 */
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthGlobalFilter.class);

    private final SecretKey key;
    private final String issuer;
    private final Set<String> whitelist;

    public JwtAuthGlobalFilter(@Value("${jwt.secret}") String secret,
                               @Value("${jwt.issuer:iam-service}") String issuer,
                               @Value("${gateway.whitelist}") String whitelistCsv) {
        // yml 列表经 @Value 注入不稳定（实测第 4 条丢失）——统一走 CSV：
        // yml 里配 gateway.whitelist-csv（逗号分隔），或回落解析标准 list 绑定
        this.whitelist = Set.copyOf(java.util.Arrays.stream(whitelistCsv.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).toList());
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.issuer = issuer;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (isWhitelisted(path)) {
            return chain.filter(exchange);
        }
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }
        try {
            var payload = Jwts.parser().verifyWith(key).requireIssuer(issuer)
                    .build().parseSignedClaims(auth.substring(7)).getPayload();
            String identityId = payload.getSubject();
            // 透传身份头给下游（下游可信网络内才有效）
            var mutated = exchange.mutate()
                    .request(r -> r.header("X-Identity-Id", identityId))
                    .build();
            return chain.filter(mutated);
        } catch (Exception e) {
            log.debug("jwt verify failed: {}", e.getMessage());
            return unauthorized(exchange);
        }
    }

    private boolean isWhitelisted(String path) {
        for (String pattern : whitelist) {
            if (pattern.endsWith("/**") && path.startsWith(pattern.substring(0, pattern.length() - 2))) return true;
            if (pattern.equals(path)) return true;
            // Ant 风格单段通配（如 /api/po/*/approval-result）
            if (pattern.contains("*") && !pattern.endsWith("/**")
                    && antMatch(pattern, path)) return true;
        }
        return false;
    }

    /** 简易 Ant 匹配：* 单段、** 多段。 */
    private boolean antMatch(String pattern, String path) {
        String[] ps = pattern.split("/");
        String[] xs = path.split("/");
        int i = 0, j = 0;
        while (i < ps.length && j < xs.length) {
            if (ps[i].equals("**")) return true;
            if (!ps[i].equals("*") && !ps[i].equals(xs[j])) return false;
            i++;
            j++;
        }
        return i == ps.length && j == xs.length;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    @Override
    public int getOrder() {
        return -100; // 早于路由与限流
    }
}
