package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.UserApplicationService;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.model.IdType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户管理接口：用户主数据的增删改查 + 密码/状态管理。
 * 真实生产需在此前置权限校验（谁能建用户/改密码），这里聚焦用例本身。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserApplicationService users;

    public UserController(UserApplicationService users) {
        this.users = users;
    }

    /** 用户列表。 */
    @GetMapping
    public R<List<Map<String, Object>>> list() {
        return R.ok(users.listUsers().stream().map(this::toView).collect(Collectors.toList()));
    }

    /** 用户详情。 */
    @GetMapping("/{identityId}")
    public R<Map<String, Object>> get(@PathVariable("identityId") String identityId) {
        return R.ok(toView(users.getUser(identityId)));
    }

    /** 新建用户（账号 + 初始密码 + 最小权限）。 */
    @PostMapping
    public R<Map<String, Object>> create(@RequestBody Map<String, String> body) {
        IdType type = body.get("idType") == null ? IdType.EMPLOYEE : IdType.valueOf(body.get("idType"));
        Identity created = users.createUser(
                body.get("name"), body.get("username"), body.get("password"),
                body.get("mobile"), type, body.get("orgId"));
        return R.ok(toView(created));
    }

    /** 更新用户基本信息。 */
    @PutMapping("/{identityId}")
    public R<Map<String, Object>> update(@PathVariable("identityId") String identityId,
                                         @RequestBody Map<String, String> body) {
        Identity updated = users.updateUser(identityId, body.get("name"),
                body.get("orgId"), body.get("deptId"));
        return R.ok(toView(updated));
    }

    /** 修改密码（同时撤销旧 token）。 */
    @PostMapping("/{identityId}/password")
    public R<Void> changePassword(@PathVariable("identityId") String identityId,
                                  @RequestBody Map<String, String> body) {
        users.changePassword(identityId, body.get("newPassword"));
        return R.ok(null);
    }

    /** 停用用户（禁身份 + 禁凭证 + 撤 token）。 */
    @PostMapping("/{identityId}/disable")
    public R<Void> disable(@PathVariable("identityId") String identityId) {
        users.disableUser(identityId);
        return R.ok(null);
    }

    /** 启用用户。 */
    @PostMapping("/{identityId}/enable")
    public R<Void> enable(@PathVariable("identityId") String identityId) {
        users.enableUser(identityId);
        return R.ok(null);
    }

    private Map<String, Object> toView(Identity identity) {
        return Map.of(
                "identityId", identity.id(),
                "idType", identity.getIdType().name(),
                "name", identity.getName(),
                "mobile", identity.getMobile() == null ? "" : identity.getMobile(),
                "orgId", identity.getOrgId() == null ? "" : identity.getOrgId(),
                "deptId", identity.getDeptId() == null ? "" : identity.getDeptId(),
                "status", identity.getStatus().name());
    }
}
