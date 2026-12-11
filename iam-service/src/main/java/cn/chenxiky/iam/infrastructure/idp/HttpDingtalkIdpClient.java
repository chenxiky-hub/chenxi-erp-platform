package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 真实钉钉 OAuth2 客户端（防腐层实现，idp.mode=real 时启用）。
 *
 * <p>授权码流程：
 * <pre>
 * 1) 授权页 https://login.dingtalk.com/oauth2/auth （response_type=code, scope=openid, state）
 * 2) 回调 code -> POST /v1.0/oauth2/userAccessToken 换 userAccessToken
 * 3) 用 accessToken 调 /v1.0/contact/users/me 取 unionId/name/mobile
 * </pre>
 * unionId 优先作为 externalId；app 凭证走环境变量。
 *
 * <p>所需权限：登录用户信息（openid）、通讯录读取（同步用）；回调域名需在钉钉后台白名单。
 */
public class HttpDingtalkIdpClient implements IdpClient {

    private final RestClient client;
    private final ObjectMapper mapper;
    private final IdpProperties.Dingtalk cfg;

    public HttpDingtalkIdpClient(ObjectMapper mapper, IdpProperties.Dingtalk cfg) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.cfg = cfg;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.DINGTALK;
    }

    @Override
    public String authorizeUrl(String redirectUri, String state) {
        requireConfig();
        String uri = (redirectUri == null || redirectUri.isBlank()) ? cfg.getRedirectUri() : redirectUri;
        if (uri == null || uri.isBlank()) {
            throw new IllegalStateException("钉钉回调地址未配置（idp.dingtalk.redirect-uri / DINGTALK_REDIRECT_URI）");
        }
        return UriComponentsBuilder
                .fromHttpUrl("https://login.dingtalk.com/oauth2/auth")
                .queryParam("client_id", cfg.getAppKey())
                .queryParam("redirect_uri", uri)
                .queryParam("response_type", "code")
                .queryParam("scope", "openid")
                .queryParam("state", state)
                .queryParam("prompt", "consent")
                .build().encode().toUriString();
    }

    @Override
    public IdpProfile exchange(String code) {
        requireConfig();
        // 1) 授权码换 userAccessToken
        Map<String, Object> tokenReq = new LinkedHashMap<>();
        tokenReq.put("clientId", cfg.getAppKey());
        tokenReq.put("clientSecret", cfg.getAppSecret());
        tokenReq.put("code", code);
        tokenReq.put("grantType", "authorization_code");
        String tokenBody = IdpHttpSupport.postJson(client,
                "https://api.dingtalk.com/v1.0/oauth2/userAccessToken", tokenReq, "钉钉授权");
        JsonNode tokenJson = parse(tokenBody);
        String userToken = text(tokenJson, "accessToken");
        if (userToken == null) {
            throw new IllegalArgumentException("钉钉授权码无效或已过期："
                    + firstText(tokenJson, "message", "errorMessage", "code"));
        }
        // 2) 取用户信息，unionId 归一
        // 钉钉 v1.0 新版 API 鉴权用专用头 x-acs-dingtalk-access-token（非标准 Bearer）
        String userBody = IdpHttpSupport.get(client,
                "https://api.dingtalk.com/v1.0/contact/users/me",
                "x-acs-dingtalk-access-token", userToken, "钉钉用户信息");
        JsonNode userJson = parse(userBody);
        String unionId = firstText(userJson, "unionId", "openId");
        if (unionId == null) {
            throw new IllegalArgumentException("钉钉未返回 unionId/openId");
        }
        return new IdpProfile(AuthProvider.DINGTALK, unionId,
                firstText(userJson, "name", "nick"),
                text(userJson, "mobile"), text(userJson, "orgId"));
    }

    private void requireConfig() {
        if (isBlank(cfg.getAppKey()) || isBlank(cfg.getAppSecret())) {
            throw new IllegalStateException("钉钉应用凭证未配置（DINGTALK_APP_KEY / DINGTALK_APP_SECRET）");
        }
    }

    private JsonNode parse(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("钉钉响应解析失败", e);
        }
    }

    private static boolean isBlank(String s) { return s == null || s.isBlank(); }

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
