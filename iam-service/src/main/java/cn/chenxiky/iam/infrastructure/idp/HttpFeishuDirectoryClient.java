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
 * 真实飞书通讯录同步客户端（idp.mode=real 时启用）。
 *
 * <p>流程：app_id/app_secret -> tenant_access_token -> 递归根部门用户列表（page_token 翻页）。
 * 字段归一到 union_id / name / mobile / department_ids，产出领域 {@link IdpProfile}。
 *
 * <p>开放平台所需权限：通讯录读取（contact:user.employee:readonly 等），
 * 且应用需可见对应部门；department_id=0 表示根部门。
 */
public class HttpFeishuDirectoryClient implements IdpDirectoryClient {

    /** 飞书 find_by_department 的 page_size 上限是 50（传 100 会报 field validation failed）。 */
    private static final int PAGE_SIZE = 50;
    private final RestClient client;
    private final ObjectMapper mapper;
    private final IdpProperties.Feishu cfg;
    private final String departmentId;
    private final int maxUsers;

    public HttpFeishuDirectoryClient(ObjectMapper mapper, IdpProperties.Feishu cfg,
                                     String departmentId, int maxUsers) {
        this.client = RestClient.create();
        this.mapper = mapper;
        this.cfg = cfg;
        this.departmentId = departmentId;
        this.maxUsers = maxUsers;
    }

    @Override
    public AuthProvider provider() {
        return AuthProvider.FEISHU;
    }

    @Override
    public List<IdpProfile> fetchAll() {
        if (isBlank(cfg.getAppId()) || isBlank(cfg.getAppSecret())) {
            throw new IllegalStateException("飞书应用凭证未配置（FEISHU_APP_ID / FEISHU_APP_SECRET）");
        }
        String tenantToken = tenantAccessToken();
        List<IdpProfile> result = new ArrayList<>();
        String pageToken = null;
        do {
            UriComponentsBuilder builder = UriComponentsBuilder
                    .fromHttpUrl("https://open.feishu.cn/open-apis/contact/v3/users/find_by_department")
                    .queryParam("department_id", departmentId)
                    .queryParam("department_id_type", "department_id")
                    .queryParam("page_size", PAGE_SIZE)
                    .queryParam("user_id_type", "union_id");
            if (pageToken != null && !pageToken.isBlank()) {
                builder.queryParam("page_token", pageToken);
            }
            String raw = IdpHttpSupport.get(client, builder.build().encode().toUriString(),
                    "Authorization", "Bearer " + tenantToken, "飞书通讯录");
            JsonNode root = parse(raw);
            if (root.path("code").asInt(0) != 0) {
                throw new IllegalStateException("飞书通讯录读取失败：" + text(root, "msg")
                        + "(code=" + root.path("code").asInt() + ")");
            }
            JsonNode data = root.path("data");
            JsonNode items = data.path("items");
            if (items.isArray()) {
                for (JsonNode item : items) {
                    String unionId = firstText(item, "union_id", "open_id", "user_id");
                    if (unionId == null) continue;
                    JsonNode deptIds = item.path("department_ids");
                    String orgId = deptIds.isArray() && !deptIds.isEmpty()
                            ? deptIds.get(0).asText() : null;
                    result.add(new IdpProfile(AuthProvider.FEISHU, unionId,
                            firstText(item, "name", "en_name"),
                            text(item, "mobile"), orgId));
                    if (result.size() >= maxUsers) return result;
                }
            }
            boolean hasMore = data.path("has_more").asBoolean(false);
            pageToken = hasMore ? text(data, "page_token") : null;
        } while (pageToken != null && !pageToken.isBlank());
        return result;
    }

    private String tenantAccessToken() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("app_id", cfg.getAppId());
        body.put("app_secret", cfg.getAppSecret());
        String raw = IdpHttpSupport.postJson(client,
                "https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal",
                body, "飞书 tenant token");
        JsonNode root = parse(raw);
        String token = text(root, "tenant_access_token");
        if (token == null) {
            throw new IllegalStateException("飞书 tenant_access_token 获取失败：" + text(root, "msg"));
        }
        return token;
    }

    private JsonNode parse(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("飞书通讯录响应解析失败", e);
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
