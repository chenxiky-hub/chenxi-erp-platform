package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户接口层：只做协议适配和用例调用，不含业务规则。
 * 本地登录仅用于自包含演示；生产入口是钉钉 / 飞书 OIDC 回调（方案 3.1）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final IdentityRepository identityRepository;
    private final JwtTokenService tokenService;

    public AuthController(IdentityRepository identityRepository, JwtTokenService tokenService) {
        this.identityRepository = identityRepository;
        this.tokenService = tokenService;
    }

    /** 本地登录：按手机号找 Identity，签发自包含 JWT。 */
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
                "expiresIn", tokenService.getExpireSeconds()));
    }
}
