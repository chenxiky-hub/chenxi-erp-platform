package cn.chenxiky.iam.infrastructure.security;

import cn.chenxiky.iam.domain.model.AccessGrant;
import cn.chenxiky.iam.domain.model.Identity;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 本地 JWT 签发与验签。对应方案 3.1：token 自包含 identity_id + scope + purpose + org_id，
 * 网关和域本地验签，不实时打 IAM。
 *
 * <p>自包含声明里带 jti（供撤销名单用），过期时间短（15min 量级，这里为演示放宽）。
 * 生产环境的 IdP OIDC 登录入口另行接入，这里先用本地登录签发。
 */
@Service
public class JwtTokenService {

    private final SecretKey key;
    private final long expireSeconds;
    private final String issuer;

    public JwtTokenService(@Value("${jwt.secret}") String secret,
                           @Value("${jwt.expire-seconds:3600}") long expireSeconds,
                           @Value("${jwt.issuer:iam-service}") String issuer) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.expireSeconds = expireSeconds;
        this.issuer = issuer;
    }

    public String issue(Identity identity) {
        Instant now = Instant.now();
        Map<String, Object> claims = new HashMap<>();
        claims.put("identity_id", identity.id());
        claims.put("id_type", identity.getIdType().name());
        claims.put("org_id", identity.getOrgId());
        claims.put("dept_id", identity.getDeptId());
        claims.put("scopes", identity.getGrants().stream()
                .map(AccessGrant::operations).toList());
        claims.put("purpose", "business");
        return Jwts.builder()
                .claims(claims)
                .subject(identity.id())
                .issuer(issuer)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .id(java.util.UUID.randomUUID().toString())
                .signWith(key)
                .compact();
    }

    /** 验签并解析完整 claims（identity_id / jti / iat）；签名不对 / 过期都会抛异常。 */
    public TokenClaims verifyAndParse(String token) {
        var payload = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return new TokenClaims(
                payload.getSubject(),
                payload.getId(),
                payload.getIssuedAt() == null ? 0 : payload.getIssuedAt().getTime() / 1000);
    }

    /** 兼容旧调用：只取 identity_id。 */
    public String verifyAndGetIdentityId(String token) {
        return verifyAndParse(token).identityId();
    }

    /** token 解析结果：身份、jti、签发时间(epoch 秒)。 */
    public record TokenClaims(String identityId, String jti, long issuedAtEpochSec) {}


    public long getExpireSeconds() {
        return expireSeconds;
    }
}
