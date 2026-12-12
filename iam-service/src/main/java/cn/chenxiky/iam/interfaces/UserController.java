package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.UserApplicationService;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.model.IdType;
import cn.chenxiky.iam.domain.repository.RoleRepository;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户管理接口：用户主数据的增删改查 + 密码/状态管理 + 登录方式/角色透出。
 * 权限：system:user:*（authority 级拦截，无权限 403）。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserApplicationService users;
    private final RoleRepository roleRepository;
    private final UserCredentialRepository credentialRepository;
    private final cn.chenxiky.iam.application.LoginAuditService loginAuditService;

    public UserController(UserApplicationService users,
                          RoleRepository roleRepository,
                          UserCredentialRepository credentialRepository,
                          cn.chenxiky.iam.application.LoginAuditService loginAuditService) {
        this.users = users;
        this.roleRepository = roleRepository;
        this.credentialRepository = credentialRepository;
        this.loginAuditService = loginAuditService;
    }

    /**
     * 用户列表（分页 + 条件查询）。
     * 返回视图含登录方式（bindings）与角色（roles）——「这个人能用哪些方式登录」是管理核心问题。
     */
    @GetMapping
    @PreAuthorize("hasAuthority('PERM_system:user:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String idType) {
        UserApplicationService.UserPage page = users.listUsersPaged(
                Math.max(1, pageNum), Math.min(Math.max(1, pageSize), 100), keyword, status, idType);
        List<Map<String, Object>> rows = page.rows().stream()
                .map(this::toDetailView)
                .collect(Collectors.toList());
        return R.ok(Map.of("rows", rows, "total", page.total()));
    }

    /** 用户详情（主数据聚合视图：基础信息 + 登录方式 + 角色 + 最近登录记录）。 */
    @GetMapping("/{identityId}")
    @PreAuthorize("hasAuthority('PERM_system:user:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> get(@PathVariable("identityId") String identityId) {
        Identity identity = users.getUser(identityId);
        Map<String, Object> view = toDetailView(identity);
        // 最近 10 次登录记录：详情页展示「这个账号怎么被使用的」
        view.put("recentLogins", loginAuditService.query(1, 10, null, identityId, null).get("rows"));
        return R.ok(view);
    }

    /** 新建用户（账号 + 初始密码 + 最小权限）。 */
    @PostMapping
    @PreAuthorize("hasAuthority('PERM_system:user:add') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, String> body) {
        IdType type = body.get("idType") == null ? IdType.EMPLOYEE : IdType.valueOf(body.get("idType"));
        Identity created = users.createUser(
                body.get("name"), body.get("username"), body.get("password"),
                body.get("mobile"), type, body.get("orgId"));
        return R.ok(toDetailView(created));
    }

    /** 更新用户基本信息。 */
    @PutMapping("/{identityId}")
    @PreAuthorize("hasAuthority('PERM_system:user:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> update(@PathVariable("identityId") String identityId,
                                         @RequestBody Map<String, String> body) {
        Identity updated = users.updateUser(identityId, body.get("name"),
                body.get("orgId"), body.get("deptId"));
        return R.ok(toDetailView(updated));
    }

    /** 修改密码（同时撤销旧 token）。 */
    @PostMapping("/{identityId}/password")
    @PreAuthorize("hasAuthority('PERM_system:user:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> changePassword(@PathVariable("identityId") String identityId,
                                  @RequestBody Map<String, String> body) {
        users.changePassword(identityId, body.get("newPassword"));
        return R.ok(null);
    }

    /** 停用用户（禁身份 + 禁凭证 + 撤 token）。 */
    @PostMapping("/{identityId}/disable")
    @PreAuthorize("hasAuthority('PERM_system:user:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> disable(@PathVariable("identityId") String identityId) {
        users.disableUser(identityId);
        return R.ok(null);
    }

    /** 启用用户。 */
    @PostMapping("/{identityId}/enable")
    @PreAuthorize("hasAuthority('PERM_system:user:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> enable(@PathVariable("identityId") String identityId) {
        users.enableUser(identityId);
        return R.ok(null);
    }

    /** 列表/详情统一视图：基础字段 + 登录方式 + 角色 + 密码账号标记。 */
    private Map<String, Object> toDetailView(Identity identity) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("identityId", identity.id());
        view.put("idType", identity.getIdType().name());
        view.put("name", identity.getName());
        view.put("mobile", identity.getMobile() == null ? "" : identity.getMobile());
        view.put("orgId", identity.getOrgId() == null ? "" : identity.getOrgId());
        view.put("deptId", identity.getDeptId() == null ? "" : identity.getDeptId());
        view.put("status", identity.getStatus().name());
        // 登录方式：local(账号密码) / feishu / dingtalk / wecom(预留)
        List<Map<String, String>> loginMethods = identity.getBindings().stream()
                .map(b -> Map.of("channel", b.idpType(), "externalId", b.externalId()))
                .collect(Collectors.toList());
        view.put("loginMethods", loginMethods);
        view.put("hasPassword", credentialRepository.findByIdentityId(identity.id()).isPresent());
        // 角色（code 集合，停用角色过滤）
        view.put("roles", roleRepository.findRolesByIdentityId(identity.id()).stream()
                .filter(cn.chenxiky.iam.domain.model.Role::canGrant)
                .map(cn.chenxiky.iam.domain.model.Role::getRoleCode)
                .toList());
        return view;
    }
}
