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
 * prod 飞书 OAuth2 授权码客户端（防腐层实现）。
 * 流程：code -> user_access_token (authen/v2/oauth/token) -> user_info (authen/v1/user_info)。
 * union_id 优先作为 externalId，保证跨应用稳定；app 凭证走环境变量，不硬编码。
 *
 * <p>飞书 v2 token 接口返回 user_access_token；user_info 用该 token 取 union_id/name/mobile。
 */
@Component
@Profile("prod")
public class HttpFeishuIdpClient implements IdpClient {

    private final RestClient client;
    private final ObjectMapper mapper;
    private final String appId;
    private final String appSecret;

    public HttpFeishuIdpClient(ObjectMapper mapper,
                               @Value("${idp.feishu.app-id:}") String appId,
                               @Value("${idp.feishu.app-secret:}") String appSecret) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.appId = appId;
        this.appSecret = appSecret;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.FEISHU;
    }

    @Override
    public IdpProfile exchange(String code) {
        if (appId.isBlank() || appSecret.isBlank()) {
            throw new IllegalStateException("飞书应用凭证未配置（idp.feishu.app-id/app-secret）");
        }
        // 1) 授权码换 user_access_token
        String tokenBody = client.post()
                .uri("https://open.feishu.cn/open-apis/authen/v2/oauth/token")
                .body(Map.of("grant_type", "authorization_code", "code", code,
                        "client_id", appId, "client_secret", appSecret))
                .retrieve().body(String.class);
        JsonNode tokenJson = parse(tokenBody);
        String userToken = text(tokenJson, "access_token");
        if (userToken == null) {
            throw new IllegalArgumentException("飞书授权码无效或已过期");
        }
        // 2) 取用户信息，union_id 归一
        String userBody = client.get()
                .uri("https://open.feishu.cn/open-apis/authen/v1/user_info")
                .header("Authorization", "Bearer " + userToken)
                .retrieve().body(String.class);
        JsonNode userJson = parse(parse(userBody).get("data"));
        String unionId = firstText(userJson, "union_id", "open_id", "user_id");
        return new IdpProfile(AuthProvider.FEISHU, unionId,
                firstText(userJson, "name", "en_name"),
                text(userJson, "mobile"), text(userJson, "tenant_key"));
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
