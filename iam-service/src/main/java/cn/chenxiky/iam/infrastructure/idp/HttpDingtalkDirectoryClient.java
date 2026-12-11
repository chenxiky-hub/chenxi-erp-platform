package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpDirectoryClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        // 递归同步整棵部门树：只拉根部门直属会漏掉全部子部门成员
        // （员工普遍挂在子部门下，根部门直属常为空或仅管理员）
        List<IdpProfile> result = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(Long.parseLong(deptId));
        while (!queue.isEmpty() && result.size() < maxUsers) {
            long current = queue.poll();
            if (!visited.add(current)) continue;
            result.addAll(usersOfDept(accessToken, current, result.size()));
            queue.addAll(childDepts(accessToken, current));
        }
        return result;
    }

    /** 拉取指定部门的直属成员（cursor 翻页）。 */
    private List<IdpProfile> usersOfDept(String accessToken, long dept, int already) {
        List<IdpProfile> result = new ArrayList<>();
        long cursor = 0;
        do {
            // 旧版 topapi：v1.0/contact/users 无部门用户列表接口，正确路径是 topapi/v2/user/list
            // 响应字段 unionid/name/mobile/dept_id_list，分页 has_more/next_cursor
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("dept_id", dept);
            body.put("cursor", cursor);
            body.put("size", PAGE_SIZE);
            body.put("contain_access_limit", false);
            String raw = IdpHttpSupport.postJson(client,
                    "https://oapi.dingtalk.com/topapi/v2/user/list?access_token=" + accessToken,
                    body, "钉钉通讯录");
            JsonNode root = parse(raw);
            if (root.path("errcode").asInt(-1) != 0) {
                throw new IllegalStateException("钉钉通讯录读取失败：" + text(root, "errmsg"));
            }
            JsonNode pageResult = root.path("result");
            JsonNode list = pageResult.path("list");
            if (list.isArray()) {
                for (JsonNode item : list) {
                    String unionId = firstText(item, "unionid", "userid");
                    if (unionId == null) continue;
                    JsonNode deptIds = item.path("dept_id_list");
                    String orgId = deptIds.isArray() && !deptIds.isEmpty()
                            ? deptIds.get(0).asText() : String.valueOf(dept);
                    result.add(new IdpProfile(AuthProvider.DINGTALK, unionId,
                            firstText(item, "name", "nick"),
                            text(item, "mobile"), orgId));
                    if (already + result.size() >= maxUsers) return result;
                }
            }
            boolean hasMore = pageResult.path("has_more").asBoolean(false);
            long next = pageResult.path("next_cursor").asLong(0);
            if (!hasMore || next <= cursor) break;
            cursor = next;
        } while (true);
        return result;
    }

    /** 拉取指定部门的一级子部门 ID 列表。 */
    private List<Long> childDepts(String accessToken, long dept) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("dept_id", dept);
        String raw = IdpHttpSupport.postJson(client,
                "https://oapi.dingtalk.com/topapi/v2/department/listsub?access_token=" + accessToken,
                body, "钉钉部门列表");
        JsonNode root = parse(raw);
        if (root.path("errcode").asInt(-1) != 0) {
            throw new IllegalStateException("钉钉部门列表读取失败：" + text(root, "errmsg"));
        }
        List<Long> ids = new ArrayList<>();
        JsonNode result = root.path("result");
        if (result.isArray()) {
            for (JsonNode d : result) {
                long id = d.path("dept_id").asLong(0);
                if (id > 0) ids.add(id);
            }
        }
        return ids;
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

    /*
     * IP 白名单与 IPv6 出口说明：
     * 钉钉白名单只支持 IPv4，而移动网络下 Java 双栈默认优先 IPv6 出口，
     * 会导致 60020（ip 不在白名单）。解法是启动时加 JVM 参数
     * -Djava.net.preferIPv4Stack=true（见启动命令），全部出站请求固定走 IPv4。
     */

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
