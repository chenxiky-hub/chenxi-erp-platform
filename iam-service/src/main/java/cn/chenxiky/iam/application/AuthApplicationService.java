package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.SmsCodeRepository;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import cn.chenxiky.iam.domain.service.IdpClient;
import cn.chenxiky.iam.domain.service.OAuthStateStore;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import cn.chenxiky.iam.domain.service.SmsSender;
import cn.chenxiky.iam.infrastructure.idp.IdpProperties;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 认证应用服务：四种登录方式的用例编排 + 真实 OAuth2 授权页下发。
 * 领域规则（密码校验、验证码校验、JIT 建账号）分散在聚合与领域服务，这里只做编排。
 *
 * <p>四种登录：
 * ① 账号密码（本地 credential）
 * ② 手机验证码（下发 + 校验 + JIT）
 * ③ 飞书 OAuth2 授权码（union_id 归一 + JIT）
 * ④ 钉钉 OAuth2 授权码（同上）
 * 成功后统一走 JwtTokenService 签发自包含 token，下游不感知登录方式差异。
 *
 * <p>真实模式下额外做 state 防 CSRF：跳转前 issue，回调时 consume 一次性校验。
 */
@Service
public class AuthApplicationService {

    private static final int SMS_TTL_SECONDS = 300;       // 验证码 5 分钟有效
    private static final int SMS_RESEND_SECONDS = 60;      // 60 秒内不可重复下发
    private static final int OAUTH_STATE_TTL_SECONDS = 300;

    private final IdentityRepository identityRepository;
    private final UserCredentialRepository credentialRepository;
    private final SmsCodeRepository smsCodeRepository;
    private final SmsSender smsSender;
    private final PasswordHasher passwordHasher;
    private final Map<AuthProvider, IdpClient> idpClients;
    private final IdentityApplicationService identityApp;
    private final JwtTokenService tokenService;
    private final IdpProperties idpProperties;
    private final OAuthStateStore stateStore;
    private final cn.chenxiky.iam.domain.repository.RoleRepository roleRepository;
    private final cn.chenxiky.iam.domain.repository.MenuRepository menuRepository;
    private final SecureRandom random = new SecureRandom();

    public AuthApplicationService(IdentityRepository identityRepository,
                                  UserCredentialRepository credentialRepository,
                                  SmsCodeRepository smsCodeRepository,
                                  SmsSender smsSender,
                                  PasswordHasher passwordHasher,
                                  @Qualifier("idpClientMap") Map<AuthProvider, IdpClient> idpClients,
                                  IdentityApplicationService identityApp,
                                  JwtTokenService tokenService,
                                  IdpProperties idpProperties,
                                  OAuthStateStore stateStore,
                                  cn.chenxiky.iam.domain.repository.RoleRepository roleRepository,
                                  cn.chenxiky.iam.domain.repository.MenuRepository menuRepository) {
        this.identityRepository = identityRepository;
        this.credentialRepository = credentialRepository;
        this.smsCodeRepository = smsCodeRepository;
        this.smsSender = smsSender;
        this.passwordHasher = passwordHasher;
        this.idpClients = idpClients;
        this.identityApp = identityApp;
        this.tokenService = tokenService;
        this.idpProperties = idpProperties;
        this.stateStore = stateStore;
        this.roleRepository = roleRepository;
        this.menuRepository = menuRepository;
    }

    /** ① 账号密码登录。 */
    public LoginResult loginByPassword(String username, String password) {
        UserCredential credential = credentialRepository.findByUsername(username)
                .orElseThrow(() -> new BizException(401, "账号或密码错误"));
        if (!credential.verify(password, passwordHasher)) {
            throw new BizException(401, "账号或密码错误");
        }
        Identity identity = requireIdentity(credential.identityId());
        return issue(identity, username);
    }

    /** ②-a 下发短信验证码：带 60 秒重发保护，返回是否透出验证码（dev）。 */
    public SmsSendResult sendSmsCode(String mobile) {
        if (!isValidMobile(mobile)) throw new BizException(400, "手机号格式不正确");
        Instant now = Instant.now();
        smsCodeRepository.find(mobile).ifPresent(prev -> {
            Duration elapsed = Duration.between(prev.issuedAt(), now);
            if (elapsed.compareTo(Duration.ofSeconds(SMS_RESEND_SECONDS)) < 0) {
                throw new BizException(429, "验证码发送过于频繁，请稍后再试");
            }
        });
        String code = String.format("%06d", random.nextInt(1_000_000));
        SmsCode smsCode = new SmsCode(mobile, code, now, now.plusSeconds(SMS_TTL_SECONDS));
        smsCodeRepository.save(mobile, smsCode);
        smsSender.sendLoginCode(mobile, code);
        return new SmsSendResult(smsSender.exposeCode() ? code : null, SMS_TTL_SECONDS);
    }

    /** ②-b 校验短信验证码并登录/注册（JIT）。验证码校验通过即消费，防重放。 */
    @Transactional
    public LoginResult loginBySms(String mobile, String code) {
        SmsCode smsCode = smsCodeRepository.find(mobile)
                .orElseThrow(() -> new BizException(400, "未获取验证码或已过期"));
        Instant now = Instant.now();
        if (!smsCode.verify(code, now)) {
            // 尝试次数推进要写回，防止暴力试码
            smsCodeRepository.save(mobile, smsCode);
            throw new BizException(400, "验证码错误或已过期");
        }
        smsCodeRepository.remove(mobile); // 一次性消费
        String identityId = identityApp.provisionByMobile(mobile);
        Identity identity = requireIdentity(identityId);
        return issue(identity, mobile);
    }

    /** 当前 IdP 模式（供前端决定「跳转授权页」还是「演示授权码」）。 */
    public String mode() {
        return idpProperties.isReal() ? "real" : "mock";
    }

    /**
     * 下发第三方授权页地址。
     * mock 模式返回 mode=mock / authorizeUrl=null，前端改用演示授权码；
     * real 模式生成一次性 state 并拼出真实授权页 URL，前端跳转后由回调页带 code+state 回来。
     */
    public AuthorizeResult authorizeUrl(AuthProvider provider, String redirectUri) {
        if (!provider.isExternal()) throw new BizException(400, "不支持的第三方登录渠道");
        if (!idpProperties.isReal()) {
            return new AuthorizeResult("mock", null, null, 0);
        }
        IdpClient client = idpClients.get(provider);
        if (client == null) throw new BizException(500, "登录渠道未配置：" + provider);
        String state = stateStore.issue(provider);
        try {
            String url = client.authorizeUrl(redirectUri, state);
            if (url == null) {
                throw new BizException(500, "当前渠道未启用真实授权页");
            }
            return new AuthorizeResult("real", url, state, OAUTH_STATE_TTL_SECONDS);
        } catch (IllegalStateException e) {
            // 凭证或回调未配置：给前端清晰可操作的提示，而不是 500
            throw new BizException(400, e.getMessage());
        }
    }

    /** ③/④ 第三方登录（兼容不带 state 的调用，mock 模式使用）。 */
    public LoginResult loginByThirdParty(AuthProvider provider, String code) {
        return loginByThirdParty(provider, code, null);
    }

    /** ③/④ 第三方 OAuth2 登录：state 校验 -> code -> IdpProfile -> 归一 -> JIT -> 签发。 */
    @Transactional
    public LoginResult loginByThirdParty(AuthProvider provider, String code, String state) {
        if (!provider.isExternal()) throw new BizException(400, "不支持的第三方登录渠道");
        // 真实模式强制校验 state，防 CSRF 与授权码重放；mock 模式无授权页故跳过
        if (idpProperties.isReal() && !stateStore.consume(provider, state)) {
            throw new BizException(401, "state 校验失败或已过期，请重新发起授权");
        }
        IdpClient client = idpClients.get(provider);
        if (client == null) throw new BizException(500, "登录渠道未配置：" + provider);
        IdpProfile profile;
        try {
            profile = client.exchange(code);
        } catch (IllegalArgumentException e) {
            throw new BizException(401, "第三方授权失败：" + e.getMessage());
        } catch (IllegalStateException e) {
            throw new BizException(400, e.getMessage());
        } catch (RuntimeException e) {
            // 兜底：第三方网络异常 / 未预期的解析异常，统一转成可展示的业务错误，避免 500 空响应
            throw new BizException(502, "第三方服务异常：" + e.getMessage());
        }
        String identityId = identityApp.provisionExternal(profile);
        Identity identity = requireIdentity(identityId);
        return issue(identity, profile.name());
    }

    private Identity requireIdentity(String identityId) {
        return identityRepository.findById(identityId)
                .orElseThrow(() -> new BizException(500, "身份数据异常"));
    }

    private LoginResult issue(Identity identity, String loginName) {
        // RBAC：登录时拉取生效角色 + 按钮权限，进 token claims 与登录结果
        List<Role> activeRoles = roleRepository.findRolesByIdentityId(identity.id()).stream()
                .filter(Role::canGrant)
                .toList();
        List<String> roleCodes = activeRoles.stream().map(Role::getRoleCode).toList();
        List<String> permissions = menuRepository.findMenusByIdentityId(identity.id()).stream()
                .filter(m -> m.getMenuType() == MenuType.BUTTON && m.getPerms() != null)
                .map(Menu::getPerms)
                .distinct()
                .toList();
        String token = tokenService.issue(identity, roleCodes, permissions);
        return new LoginResult(token, identity.id(), loginName,
                identity.getIdType().name(), identity.getStatus().name(),
                tokenService.getExpireSeconds(), roleCodes, permissions);
    }

    private static boolean isValidMobile(String mobile) {
        return mobile != null && mobile.matches("1[3-9]\\d{9}");
    }

    /** 登录结果。loginName 用于页面水印/顶部展示；roles/permissions 供前端 v-permission。 */
    public record LoginResult(String token, String identityId, String loginName,
                              String idType, String status, long expiresIn,
                              List<String> roles, List<String> permissions) {}

    /** 验证码下发结果：dev 透出验证码供演示，prod 为 null。 */
    public record SmsSendResult(String devCode, int expiresIn) {}

    /** 授权页下发结果：mode=mock 时 authorizeUrl/state 为 null。 */
    public record AuthorizeResult(String mode, String authorizeUrl,
                                  String state, int expiresIn) {}
}
