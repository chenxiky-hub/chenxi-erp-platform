package cn.chenxiky.procurement.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.List;

/**
 * JWT 验签（采购域侧）：采信 iam-service 签发的 token（同密钥本地验签），
 * 本域只验签与解析 claims（roles / permissions），不签发。
 * 对应「读写非对称 + 域本地验签」的设计：下游域不实时打 IAM。
 */
@Service
public class JwtTokenService {

    private final SecretKey key;
    private final String issuer;

    public JwtTokenService(@Value("${jwt.secret}") String secret,
                           @Value("${jwt.issuer:iam-service}") String issuer) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.issuer = issuer;
    }

    /** 验签并解析 claims；签名不对 / 过期抛异常。 */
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
                payload.getIssuedAt() == null ? 0 : payload.getIssuedAt().getTime() / 1000,
                readList(payload.get("roles")),
                readList(payload.get("permissions")));
    }

    private List<String> readList(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    /** token 解析结果：身份、jti、签发时间、角色、权限。 */
    public record TokenClaims(String identityId, String jti, long issuedAtEpochSec,
                              List<String> roles, List<String> permissions) {
    }
}
