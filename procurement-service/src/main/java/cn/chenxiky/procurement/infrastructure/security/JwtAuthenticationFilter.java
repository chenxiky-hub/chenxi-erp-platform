package cn.chenxiky.procurement.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 采购域 JWT 验签过滤器：与 iam 同密钥本地验签，claims 的
 * roles → ROLE_*、permissions → PERM_* 写入 authorities。
 * 域内不做 token 撤销名单（撤销逻辑归 iam 签发方，域间信任窗口由 token 短时效兜底）。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService tokenService;

    public JwtAuthenticationFilter(JwtTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                JwtTokenService.TokenClaims claims = tokenService.verifyAndParse(header.substring(7));
                List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
                claims.roles().forEach(r -> authorities.add(
                        new SimpleGrantedAuthority("ROLE_" + r.toUpperCase())));
                claims.permissions().forEach(p -> authorities.add(
                        new SimpleGrantedAuthority("PERM_" + p)));
                var auth = new UsernamePasswordAuthenticationToken(
                        claims.identityId(), null, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"code\":401,\"message\":\"未登录或登录已过期\",\"data\":null}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
