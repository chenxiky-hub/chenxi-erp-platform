package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * prod 钉钉 OAuth2 客户端（防腐层实现）。
 * 流程：code -> userAccessToken (/v1.0/oauth2/userAccessToken) -> 用户信息 (/v1.0/contact/users/me)。
 * unionId 优先作为 externalId，保证跨应用稳定；app 凭证走环境变量。
 */
@Component
@Profile("prod")
public class HttpDingtalkIdpClient implements IdpClient {

    private final RestClient client;
    private final ObjectMapper mapper;
    private final String appKey;
    private final String appSecret;

    public HttpDingtalkIdpClient(ObjectMapper mapper,
                                 @Value("${idp.dingtalk.app-key:}") String appKey,
                                 @Value("${idp.dingtalk.app-secret:}") String appSecret) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.appKey = appKey;
        this.appSecret = appSecret;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.DINGTALK;
    }

    @Override
    public IdpProfile exchange(String code) {
        if (appKey.isBlank() || appSecret.isBlank()) {
            throw new IllegalStateException("钉钉应用凭证未配置（idp.dingtalk.app-key/app-secret）");
        }
        // 1) 授权码换 userAccessToken
        String tokenBody = client.post()
                .uri("https://api.dingtalk.com/v1.0/oauth2/userAccessToken")
                .body(Map.of("clientId", appKey, "clientSecret", appSecret,
                        "code", code, "grantType", "authorization_code"))
                .retrieve().body(String.class);
        JsonNode tokenJson = parse(tokenBody);
        String userToken = text(tokenJson, "accessToken");
        if (userToken == null) {
            throw new IllegalArgumentException("钉钉授权码无效或已过期");
        }
        // 2) 取用户信息，unionId 归一
        String userBody = client.get()
                .uri("https://api.dingtalk.com/v1.0/contact/users/me")
                .header("Authorization", "Bearer " + userToken)
                .retrieve().body(String.class);
        JsonNode userJson = parse(userBody);
        String unionId = firstText(userJson, "unionId", "openId");
        return new IdpProfile(AuthProvider.DINGTALK, unionId,
                firstText(userJson, "name", "nick"),
                text(userJson, "mobile"), text(userJson, "orgId"));
    }

    private JsonNode parse(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("钉钉响应解析失败", e);
        }
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? null : v.asText();
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String f : fields) {
            String v = text(node, f);
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }
}
