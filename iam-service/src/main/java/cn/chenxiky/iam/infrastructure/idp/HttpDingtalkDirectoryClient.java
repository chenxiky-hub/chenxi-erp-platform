package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpDirectoryClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 真实钉钉通讯录同步客户端（idp.mode=real 时启用）。
 *
 * <p>流程：appKey/appSecret -> 企业内部 accessToken -> 按部门分页拉用户（cursor 翻页）。
 * 字段归一到 unionId / name / mobile / deptIdList，产出领域 {@link IdpProfile}。
 *
 * <p>钉钉新版 API 使用 {@code x-acs-dingtalk-access-token} 头传递 token；
 * 所需权限：通讯录部门成员读权限，根部门 deptId 通常为 1。
 */
public class HttpDingtalkDirectoryClient implements IdpDirectoryClient {

    private static final int PAGE_SIZE = 100;
    private final RestClient client;
    private final ObjectMapper mapper;
    private final IdpProperties.Dingtalk cfg;
    private final String deptId;
    private final int maxUsers;

    public HttpDingtalkDirectoryClient(ObjectMapper mapper, IdpProperties.Dingtalk cfg,
                                       String deptId, int maxUsers) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.cfg = cfg;
        this.deptId = deptId;
        this.maxUsers = maxUsers;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.DINGTALK;
    }

    @Override
    public List<IdpProfile> fetchAll() {
        if (isBlank(cfg.getAppKey()) || isBlank(cfg.getAppSecret())) {
            throw new IllegalStateException("钉钉应用凭证未配置（DINGTALK_APP_KEY / DINGTALK_APP_SECRET）");
        }
        String accessToken = accessToken();
        List<IdpProfile> result = new ArrayList<>();
        long cursor = 0;
        do {
            UriComponentsBuilder builder = UriComponentsBuilder
                    .fromHttpUrl("https://api.dingtalk.com/v1.0/contact/users")
                    .queryParam("deptId", deptId)
                    .queryParam("cursor", cursor)
                    .queryParam("size", PAGE_SIZE);
            String raw = IdpHttpSupport.get(client, builder.build().encode().toUriString(),
                    "x-acs-dingtalk-access-token", accessToken, "钉钉通讯录");
            JsonNode root = parse(raw);
            JsonNode list = root.path("list");
            if (list.isArray()) {
                for (JsonNode item : list) {
                    String unionId = firstText(item, "unionId", "openId", "userid");
                    if (unionId == null) continue;
                    JsonNode deptIds = item.path("deptIdList");
                    String orgId = deptIds.isArray() && !deptIds.isEmpty()
                            ? deptIds.get(0).asText() : deptId;
                    result.add(new IdpProfile(AuthProvider.DINGTALK, unionId,
                            firstText(item, "name", "nick"),
                            text(item, "mobile"), orgId));
                    if (result.size() >= maxUsers) return result;
                }
            }
            boolean hasMore = root.path("hasMore").asBoolean(false);
            long next = root.path("nextCursor").asLong(0);
            if (!hasMore || next <= cursor) break;
            cursor = next;
        } while (true);
        return result;
    }

    private String accessToken() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("appKey", cfg.getAppKey());
        body.put("appSecret", cfg.getAppSecret());
        String raw = IdpHttpSupport.postJson(client,
                "https://api.dingtalk.com/v1.0/oauth2/accessToken", body, "钉钉 access token");
        JsonNode root = parse(raw);
        String token = text(root, "accessToken");
        if (token == null) {
            throw new IllegalStateException("钉钉 accessToken 获取失败：" + text(root, "message"));
        }
        return token;
    }

    private JsonNode parse(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("钉钉通讯录响应解析失败", e);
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
