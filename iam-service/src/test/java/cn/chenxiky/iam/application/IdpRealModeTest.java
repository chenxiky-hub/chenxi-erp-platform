package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import cn.chenxiky.iam.domain.repository.SmsCodeRepository;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import cn.chenxiky.iam.domain.service.IdpClient;
import cn.chenxiky.iam.domain.service.OAuthStateStore;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import cn.chenxiky.iam.domain.service.SmsSender;
import cn.chenxiky.iam.infrastructure.idp.IdpProperties;
import cn.chenxiky.iam.infrastructure.security.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * 真实模式（idp.mode=real）防护行为的纯单元测试：
 * 凭证缺失给可操作提示、state 强制一次性校验、授权页 URL 拼接正确。
 * 不加载 Spring context（避免第二个 H2 数据源），也不依赖真实企业凭证。
 */
@ExtendWith(MockitoExtension.class)
class IdpRealModeTest {

    @Mock IdentityRepository identityRepository;
    @Mock UserCredentialRepository credentialRepository;
    @Mock SmsCodeRepository smsCodeRepository;
    @Mock SmsSender smsSender;
    @Mock PasswordHasher passwordHasher;
    @Mock IdentityApplicationService identityApp;
    @Mock JwtTokenService tokenService;
    @Mock OAuthStateStore stateStore;
    @Mock cn.chenxiky.iam.domain.repository.RoleRepository roleRepository;
    @Mock cn.chenxiky.iam.domain.repository.MenuRepository menuRepository;

    /** 模拟「凭证未配置」的真实客户端：authorizeUrl 抛可操作提示。 */
    private final IdpClient feishuClient = new IdpClient() {
        @Override public AuthProvider provider() { return AuthProvider.FEISHU; }
        @Override public IdpProfile exchange(String code) {
            throw new IllegalArgumentException("不应在凭证未配置时调用 exchange");
        }
        @Override public String authorizeUrl(String redirectUri, String state) {
            throw new IllegalStateException("飞书应用凭证未配置（FEISHU_APP_ID / FEISHU_APP_SECRET）");
        }
    };

    /** 模拟「凭证已配置」的真实客户端：返回带 state 的授权页。 */
    private final IdpClient configuredClient = new IdpClient() {
        @Override public AuthProvider provider() { return AuthProvider.FEISHU; }
        @Override public IdpProfile exchange(String code) { return null; }
        @Override public String authorizeUrl(String redirectUri, String state) {
            return "https://open.feishu.cn/open-apis/authen/v1/authorize"
                    + "?app_id=cli_test&redirect_uri=" + redirectUri + "&state=" + state;
        }
    };

    private AuthApplicationService serviceWith(IdpClient client) {
        IdpProperties props = new IdpProperties();
        props.setMode("real");
        return new AuthApplicationService(identityRepository, credentialRepository,
                smsCodeRepository, smsSender, passwordHasher,
                Map.of(AuthProvider.FEISHU, client), identityApp, tokenService,
                props, stateStore, roleRepository, menuRepository);
    }

    @Test
    void authorizeUrl_withoutCredentials_givesActionableError() {
        when(stateStore.issue(AuthProvider.FEISHU)).thenReturn("st-1");
        BizException ex = assertThrows(BizException.class,
                () -> serviceWith(feishuClient).authorizeUrl(AuthProvider.FEISHU, null));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("凭证未配置"), ex.getMessage());
    }

    @Test
    void authorizeUrl_withCredentials_includesState() {
        when(stateStore.issue(AuthProvider.FEISHU)).thenReturn("st-abc");
        var result = serviceWith(configuredClient)
                .authorizeUrl(AuthProvider.FEISHU, "https://erp.example.com/auth/callback");
        assertEquals("real", result.mode());
        assertEquals(300, result.expiresIn());
        assertTrue(result.authorizeUrl().contains("state=st-abc"));
        assertTrue(result.authorizeUrl().contains("redirect_uri=https://erp.example.com/auth/callback"));
    }

    @Test
    void thirdPartyLogin_withoutState_isRejected() {
        when(stateStore.consume(eq(AuthProvider.FEISHU), isNull())).thenReturn(false);
        BizException ex = assertThrows(BizException.class,
                () -> serviceWith(configuredClient)
                        .loginByThirdParty(AuthProvider.FEISHU, "some-code"));
        assertEquals(401, ex.getCode());
        assertTrue(ex.getMessage().contains("state"), ex.getMessage());
        // state 无效时绝不调用第三方接口
        verifyNoInteractions(identityApp);
    }
}
