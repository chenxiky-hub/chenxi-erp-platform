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
 * 真实飞书 OAuth2 客户端（防腐层实现，idp.mode=real 时启用）。
 *
 * <p>授权码流程：
 * <pre>
 * 1) 授权页 https://open.feishu.cn/open-apis/authen/v1/authorize  （带 state 防 CSRF）
 * 2) 回调 code -> POST /open-apis/authen/v2/oauth/token 换 user_access_token
 * 3) 用 user_access_token 调 /open-apis/authen/v1/user_info 取 union_id/name/mobile
 * </pre>
 * union_id 优先作为 externalId，保证跨应用稳定；app 凭证走环境变量，不硬编码。
 *
 * <p>所需开放平台权限：获取用户基本信息（authen:user_info）、通讯录读取（同步用）。
 */
public class HttpFeishuIdpClient implements IdpClient {

    private final RestClient client;
    private final ObjectMapper mapper;
    private final IdpProperties.Feishu cfg;

    public HttpFeishuIdpClient(ObjectMapper mapper, IdpProperties.Feishu cfg) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.cfg = cfg;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.FEISHU;
    }

    @Override
    public String authorizeUrl(String redirectUri, String state) {
        requireConfig();
        String uri = (redirectUri == null || redirectUri.isBlank()) ? cfg.getRedirectUri() : redirectUri;
        if (uri == null || uri.isBlank()) {
            throw new IllegalStateException("飞书回调地址未配置（idp.feishu.redirect-uri / FEISHU_REDIRECT_URI）");
        }
        return UriComponentsBuilder
                .fromHttpUrl("https://open.feishu.cn/open-apis/authen/v1/authorize")
                .queryParam("app_id", cfg.getAppId())
                .queryParam("redirect_uri", uri)
                .queryParam("state", state)
                .build().encode().toUriString();
    }

    @Override
    public IdpProfile exchange(String code) {
        requireConfig();
        // 1) 授权码换 user_access_token（v2 token 接口，JSON body）
        Map<String, Object> tokenReq = new LinkedHashMap<>();
        tokenReq.put("grant_type", "authorization_code");
        tokenReq.put("client_id", cfg.getAppId());
        tokenReq.put("client_secret", cfg.getAppSecret());
        tokenReq.put("code", code);
        if (cfg.getRedirectUri() != null && !cfg.getRedirectUri().isBlank()) {
            tokenReq.put("redirect_uri", cfg.getRedirectUri());
        }
        String tokenBody = IdpHttpSupport.postJson(client,
                "https://open.feishu.cn/open-apis/authen/v2/oauth/token", tokenReq, "飞书授权");
        JsonNode tokenJson = parse(tokenBody);
        int retCode = tokenJson.path("code").asInt(0);
        String userToken = text(tokenJson, "access_token");
        if (retCode != 0 || userToken == null) {
            throw new IllegalArgumentException("飞书授权码无效或已过期："
                    + text(tokenJson, "message") + "(code=" + retCode + ")");
        }
        // 2) 取用户信息，union_id 归一
        String userBody = IdpHttpSupport.get(client,
                "https://open.feishu.cn/open-apis/authen/v1/user_info",
                "Authorization", "Bearer " + userToken, "飞书用户信息");
        JsonNode userJson = parse(parse(userBody).get("data"));
        String unionId = firstText(userJson, "union_id", "open_id", "user_id");
        if (unionId == null) {
            throw new IllegalArgumentException("飞书未返回 union_id/open_id");
        }
        return new IdpProfile(AuthProvider.FEISHU, unionId,
                firstText(userJson, "name", "en_name"),
                text(userJson, "mobile"), text(userJson, "tenant_key"));
    }

    private void requireConfig() {
        if (isBlank(cfg.getAppId()) || isBlank(cfg.getAppSecret())) {
            throw new IllegalStateException("飞书应用凭证未配置（FEISHU_APP_ID / FEISHU_APP_SECRET）");
        }
    }

    private JsonNode parse(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("飞书响应解析失败", e);
        }
    }

    private JsonNode parse(JsonNode node) {
        if (node == null) throw new IllegalStateException("飞书响应缺少 data 节点");
        return node;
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
