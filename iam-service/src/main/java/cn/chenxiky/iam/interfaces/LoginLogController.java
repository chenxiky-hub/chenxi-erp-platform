package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.LoginAuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 登录日志接口：分页查询 + 筛选。
 * 权限：system:log:list（查询）；敏感字段（tokenJti）不透出。
 */
@RestController
@RequestMapping("/api/login-logs")
public class LoginLogController {

    private final LoginAuditService auditService;

    public LoginLogController(LoginAuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_system:log:list') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String loginType,
            @RequestParam(required = false) String identityId,
            @RequestParam(required = false) Boolean success) {
        return R.ok(auditService.query(pageNum, pageSize, loginType, identityId, success));
    }
}
