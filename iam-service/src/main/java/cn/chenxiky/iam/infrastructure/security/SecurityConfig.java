package cn.chenxiky.iam.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 安全配置：无状态 JWT，登录接口放行，其余需认证。
 * 方法级 @PreAuthorize 开启（PERM_* authority 校验），管理接口按权限标识拦截。
 *
 * <p>诚实落点：真实场景要接钉钉 / 飞书 OIDC 授权码 + PKCE（方案 3.1③④），
 * 这里为自包含演示先用本地登录签发 JWT。两个 ClientRegistration 的配置位在 application.yml 用注释留出。
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain chain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**", "/api/internal/**", "/h2-console/**", "/actuator/**").permitAll()
                        // 管理接口登录态即可进（细粒度 PERM_* 由 @PreAuthorize 方法级校验）
                        .anyRequest().authenticated())
                // 未认证统一返回 401 + JSON（与网关口径一致），避免 403 空响应让前端无法提示
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(401);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"code\":401,\"message\":\"未登录或登录已过期\",\"data\":null}");
                })
                // 已登录但无权限：403 + JSON（前端可提示「无操作权限」）
                .accessDeniedHandler((req, res, ex) -> {
                    res.setStatus(403);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"code\":403,\"message\":\"无操作权限，请联系管理员\",\"data\":null}");
                }))
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
