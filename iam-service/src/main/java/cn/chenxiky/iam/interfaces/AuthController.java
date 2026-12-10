package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.AuthApplicationService;
import cn.chenxiky.iam.application.IdentityApplicationService;
import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证接口层：只做协议适配与用例调用，不含业务规则。
 * 五种入口：
 * <ul>
 *   <li>/auth/login          手机号直登（历史演示，保留兼容）</li>
 *   <li>/auth/login/password 账号密码</li>
 *   <li>/auth/sms/send       下发短信验证码</li>
 *   <li>/auth/login/sms      短信验证码登录（含 JIT 注册）</li>
 *   <li>/auth/login/{feishu|dingtalk}  第三方授权码登录（含 JIT 建账号）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthApplicationService authApp;
    private final IdentityRepository identityRepository;
    private final JwtTokenService tokenService;

    public AuthController(AuthApplicationService authApp,
                          IdentityRepository identityRepository,
                          JwtTokenService tokenService) {
        this.authApp = authApp;
        this.identityRepository = identityRepository;
        this.tokenService = tokenService;
    }

    /** 账号密码登录。 */
    @PostMapping("/login/password")
    public R<AuthApplicationService.LoginResult> loginByPassword(@RequestBody Map<String, String> body) {
        return R.ok(authApp.loginByPassword(body.get("username"), body.get("password")));
    }

    /** 下发短信验证码（dev 响应中透出 code 便于演示，prod 恒为 null）。 */
    @PostMapping("/sms/send")
    public R<AuthApplicationService.SmsSendResult> sendSmsCode(@RequestBody Map<String, String> body) {
        return R.ok(authApp.sendSmsCode(body.get("mobile")));
    }

    /** 短信验证码登录。 */
    @PostMapping("/login/sms")
    public R<AuthApplicationService.LoginResult> loginBySms(@RequestBody Map<String, String> body) {
        return R.ok(authApp.loginBySms(body.get("mobile"), body.get("code")));
    }

    /** 飞书授权码登录。 */
    @PostMapping("/login/feishu")
    public R<AuthApplicationService.LoginResult> loginByFeishu(@RequestBody Map<String, String> body) {
        return R.ok(authApp.loginByThirdParty(AuthProvider.FEISHU, body.get("code")));
    }

    /** 钉钉授权码登录。 */
    @PostMapping("/login/dingtalk")
    public R<AuthApplicationService.LoginResult> loginByDingtalk(@RequestBody Map<String, String> body) {
        return R.ok(authApp.loginByThirdParty(AuthProvider.DINGTALK, body.get("code")));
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
}
