package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.SmsCodeRepository;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import cn.chenxiky.iam.domain.service.IdpClient;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import cn.chenxiky.iam.domain.service.SmsSender;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * 认证应用服务：四种登录方式的用例编排。
 * 领域规则（密码校验、验证码校验、JIT 建账号）分散在聚合与领域服务，这里只做编排。
 *
 * <p>四种登录：
 * ① 账号密码（本地 credential）
 * ② 手机验证码（下发 + 校验 + JIT）
 * ③ 飞书 OAuth2 授权码（union_id 归一 + JIT）
 * ④ 钉钉 OAuth2 授权码（同上）
 * 成功后统一走 JwtTokenService 签发自包含 token，下游不感知登录方式差异。
 */
@Service
public class AuthApplicationService {

    private static final int SMS_TTL_SECONDS = 300;       // 验证码 5 分钟有效
    private static final int SMS_RESEND_SECONDS = 60;      // 60 秒内不可重复下发

    private final IdentityRepository identityRepository;
    private final UserCredentialRepository credentialRepository;
    private final SmsCodeRepository smsCodeRepository;
    private final SmsSender smsSender;
    private final PasswordHasher passwordHasher;
    private final Map<AuthProvider, IdpClient> idpClients;
    private final IdentityApplicationService identityApp;
    private final JwtTokenService tokenService;
    private final SecureRandom random = new SecureRandom();

    public AuthApplicationService(IdentityRepository identityRepository,
                                  UserCredentialRepository credentialRepository,
                                  SmsCodeRepository smsCodeRepository,
                                  SmsSender smsSender,
                                  PasswordHasher passwordHasher,
                                  Map<AuthProvider, IdpClient> idpClients,
                                  IdentityApplicationService identityApp,
                                  JwtTokenService tokenService) {
        this.identityRepository = identityRepository;
        this.credentialRepository = credentialRepository;
        this.smsCodeRepository = smsCodeRepository;
        this.smsSender = smsSender;
        this.passwordHasher = passwordHasher;
        this.idpClients = idpClients;
        this.identityApp = identityApp;
        this.tokenService = tokenService;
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

    /** ③/④ 第三方 OAuth2 登录：code -> IdpProfile -> 归一 -> JIT -> 签发。 */
    @Transactional
    public LoginResult loginByThirdParty(AuthProvider provider, String code) {
        if (!provider.isExternal()) throw new BizException(400, "不支持的第三方登录渠道");
        IdpClient client = idpClients.get(provider);
        if (client == null) throw new BizException(500, "登录渠道未配置：" + provider);
        IdpProfile profile;
        try {
            profile = client.exchange(code);
        } catch (IllegalArgumentException e) {
            throw new BizException(401, "第三方授权失败：" + e.getMessage());
        }
        String identityId = identityApp.provisionExternal(profile);
        Identity identity = requireIdentity(identityId);
        return issue(identity, profile.externalId());
    }

    private Identity requireIdentity(String identityId) {
        return identityRepository.findById(identityId)
                .orElseThrow(() -> new BizException(500, "身份数据异常"));
    }

    private LoginResult issue(Identity identity, String loginName) {
        String token = tokenService.issue(identity);
        return new LoginResult(token, identity.id(), loginName,
                identity.getIdType().name(), identity.getStatus().name(),
                tokenService.getExpireSeconds());
    }

    private static boolean isValidMobile(String mobile) {
        return mobile != null && mobile.matches("1[3-9]\\d{9}");
    }

    /** 登录结果。loginName 用于页面水印/顶部展示（手机号或第三方 union_id）。 */
    public record LoginResult(String token, String identityId, String loginName,
                              String idType, String status, long expiresIn) {}

    /** 验证码下发结果：dev 透出验证码供演示，prod 为 null。 */
    public record SmsSendResult(String devCode, int expiresIn) {}
}
