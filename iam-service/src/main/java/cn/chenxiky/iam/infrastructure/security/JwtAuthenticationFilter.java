package cn.chenxiky.iam.infrastructure.security;

import cn.chenxiky.iam.infrastructure.cache.TokenBlacklist;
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
 * JWT 验签过滤器：本地验签 + 撤销名单校验，不查库、不打 IdP。
 * 对应方案 3.1 PEP——验签通过后还要查 blacklist（离职即时失效）。
 *
 * <p>RBAC 扩展：claims 里的 roles → ROLE_{code}、permissions → PERM_{perms} 写入 authorities，
 * 控制器可用 hasAuthority / @PreAuthorize 做细粒度校验；旧 token 无 roles 时兜底 ROLE_USER。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenService tokenService;
    private final TokenBlacklist blacklist;

    public JwtAuthenticationFilter(JwtTokenService tokenService, TokenBlacklist blacklist) {
        this.tokenService = tokenService;
        this.blacklist = blacklist;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            boolean rejected = false;
            try {
                JwtTokenService.TokenClaims claims = tokenService.verifyAndParse(token);
                boolean revoked = blacklist.isJtiRevoked(claims.jti())
                        || blacklist.isIdentityRevokedAfter(claims.identityId(), claims.issuedAtEpochSec());
                if (!revoked) {
                    List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                    authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
                    claims.roles().forEach(r -> authorities.add(
                            new SimpleGrantedAuthority("ROLE_" + r.toUpperCase())));
                    claims.permissions().forEach(p -> authorities.add(
                            new SimpleGrantedAuthority("PERM_" + p)));
                    var auth = new UsernamePasswordAuthenticationToken(
                            claims.identityId(), null, authorities);
                    // 菜单/用户树等端点需要的身份头透传
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } else {
                    // 携带了 token 但已撤销：直接 401，不能退化成匿名访问
                    // （否则 /api/internal/** 这类 permitAll 路径会绕过失效拦截）
                    rejected = true;
                }
            } catch (Exception ignored) {
                // 带 token 但验签失败：同样直接拒绝，不放行到匿名
                rejected = true;
            }
            if (rejected) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
