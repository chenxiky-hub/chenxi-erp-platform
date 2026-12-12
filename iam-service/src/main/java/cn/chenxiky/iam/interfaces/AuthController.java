package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.AuthApplicationService;
import cn.chenxiky.iam.application.LoginAuditService;
import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.model.LoginLog;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证接口层：只做协议适配与用例调用，不含业务规则。
 * 五种入口 + 授权页下发 + 登录审计埋点（成功/失败均记 login_log）：
 * <ul>
 *   <li>GET  /auth/authorize-url/{feishu|dingtalk}  下发真实授权页地址（含一次性 state）</li>
 *   <li>POST /auth/login/password 账号密码</li>
 *   <li>POST /auth/sms/send       下发短信验证码</li>
 *   <li>POST /auth/login/sms      短信验证码登录（含 JIT 注册）</li>
 *   <li>POST /auth/login/{feishu|dingtalk}  第三方授权码登录（code + state，含 JIT 建账号）</li>
 *   <li>POST /auth/login          手机号直登（历史演示，保留兼容）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthApplicationService authApp;
    private final IdentityRepository identityRepository;
    private final JwtTokenService tokenService;
    private final LoginAuditService audit;

    public AuthController(AuthApplicationService authApp,
                          IdentityRepository identityRepository,
                          JwtTokenService tokenService,
                          LoginAuditService audit) {
        this.authApp = authApp;
        this.identityRepository = identityRepository;
        this.tokenService = tokenService;
        this.audit = audit;
    }

    /** 模式探测：不生成 state，供前端初始化登录页。 */
    @GetMapping("/mode")
    public R<Map<String, Object>> mode() {
        return R.ok(Map.of("mode", authApp.mode()));
    }

    /** 下发第三方授权页地址。mock 模式返回 mode=mock，前端改用演示授权码。 */
    @GetMapping("/authorize-url/{provider}")
    public R<AuthApplicationService.AuthorizeResult> authorizeUrl(
            @PathVariable("provider") String provider,
            @RequestParam(value = "redirectUri", required = false) String redirectUri) {
        return R.ok(authApp.authorizeUrl(parseProvider(provider), redirectUri));
    }

    /** 账号密码登录。 */
    @PostMapping("/login/password")
    public R<AuthApplicationService.LoginResult> loginByPassword(@RequestBody Map<String, String> body,
                                                                 HttpServletRequest request) {
        String username = body.get("username");
        try {
            AuthApplicationService.LoginResult result = authApp.loginByPassword(username, body.get("password"));
            audit.recordSuccess(result.identityId(), username, LoginLog.LoginType.PASSWORD,
                    jtiOf(result.token()), request);
            return R.ok(result);
        } catch (BizException e) {
            audit.recordFailure(null, username, LoginLog.LoginType.PASSWORD, e.getMessage(), request);
            throw e;
        }
    }

    /** 下发短信验证码（dev 响应中透出 code 便于演示，prod 恒为 null）。 */
    @PostMapping("/sms/send")
    public R<AuthApplicationService.SmsSendResult> sendSmsCode(@RequestBody Map<String, String> body) {
        return R.ok(authApp.sendSmsCode(body.get("mobile")));
    }

    /** 短信验证码登录。 */
    @PostMapping("/login/sms")
    public R<AuthApplicationService.LoginResult> loginBySms(@RequestBody Map<String, String> body,
                                                            HttpServletRequest request) {
        String mobile = body.get("mobile");
        try {
            AuthApplicationService.LoginResult result = authApp.loginBySms(mobile, body.get("code"));
            audit.recordSuccess(result.identityId(), mobile, LoginLog.LoginType.SMS,
                    jtiOf(result.token()), request);
            return R.ok(result);
        } catch (BizException e) {
            audit.recordFailure(null, mobile, LoginLog.LoginType.SMS, e.getMessage(), request);
            throw e;
        }
    }

    /** 飞书授权码登录（真实模式需带 state）。 */
    @PostMapping("/login/feishu")
    public R<AuthApplicationService.LoginResult> loginByFeishu(@RequestBody Map<String, String> body,
                                                               HttpServletRequest request) {
        return thirdPartyLogin(AuthProvider.FEISHU, LoginLog.LoginType.FEISHU,
                body.get("code"), body.get("state"), request);
    }

    /** 钉钉授权码登录（真实模式需带 state）。 */
    @PostMapping("/login/dingtalk")
    public R<AuthApplicationService.LoginResult> loginByDingtalk(@RequestBody Map<String, String> body,
                                                                 HttpServletRequest request) {
        return thirdPartyLogin(AuthProvider.DINGTALK, LoginLog.LoginType.DINGTALK,
                body.get("code"), body.get("state"), request);
    }

    /** 第三方登录统一埋点。 */
    private R<AuthApplicationService.LoginResult> thirdPartyLogin(AuthProvider provider,
                                                                  LoginLog.LoginType type,
                                                                  String code, String state,
                                                                  HttpServletRequest request) {
        try {
            AuthApplicationService.LoginResult result = authApp.loginByThirdParty(provider, code, state);
            audit.recordSuccess(result.identityId(), result.loginName(), type,
                    jtiOf(result.token()), request);
            return R.ok(result);
        } catch (BizException e) {
            audit.recordFailure(null, code, type, e.getMessage(), request);
            throw e;
        }
    }

    /**
     * 历史演示入口：按手机号直接找身份签发 token。
     * 保留是为了不破坏既有联调；新客户端应使用上面四种正式登录方式。
     */
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String mobile = body.get("mobile");
        Identity identity = identityRepository.findByIdpExternalId("local", mobile)
                .orElseThrow(() -> new IllegalArgumentException("手机号未绑定身份：" + mobile));
        if (!identity.getStatus().canTransact()) {
            throw new IllegalArgumentException("账号不可登录，状态：" + identity.getStatus());
        }
        String token = tokenService.issue(identity);
        return R.ok(Map.of(
                "token", token,
                "identityId", identity.id(),
                "loginName", mobile,
                "expiresIn", tokenService.getExpireSeconds()));
    }

    /** 从签发的 token 提取 jti（登录日志指纹，供按会话踢下线）。 */
    private String jtiOf(String token) {
        try {
            return tokenService.verifyAndParse(token).jti();
        } catch (Exception e) {
            return null;
        }
    }

    private AuthProvider parseProvider(String raw) {
        if ("feishu".equalsIgnoreCase(raw)) return AuthProvider.FEISHU;
        if ("dingtalk".equalsIgnoreCase(raw)) return AuthProvider.DINGTALK;
        throw new BizException(400, "不支持的第三方渠道：" + raw);
    }
}
