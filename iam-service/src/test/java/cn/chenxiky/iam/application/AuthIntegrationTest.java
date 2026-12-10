package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.AuthProvider;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 认证用例集成测试：跑真实 Spring 容器（dev profile + H2），验证四种登录与用户 CRUD 的完整链路。
 * 用 @Order 固定顺序，避免测试间数据干扰（H2 内存库社区共享）。
 */
@SpringBootTest
@ActiveProfiles("dev")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AuthIntegrationTest {

    @Autowired AuthApplicationService authApp;
    @Autowired UserApplicationService users;

    @Test
    @Order(1)
    void passwordLoginSuccessAndWrongPassword() {
        AuthApplicationService.LoginResult ok = authApp.loginByPassword("13800000000", "123456");
        assertNotNull(ok.token());
        assertEquals("13800000000", ok.loginName());
        assertTrue(ok.token().length() > 20, "应签发 JWT");
        assertThrows(BizException.class, () -> authApp.loginByPassword("13800000000", "wrongpass"));
        assertThrows(BizException.class, () -> authApp.loginByPassword("nobody", "123456"));
    }

    @Test
    @Order(2)
    void smsLoginWithJitRegistration() {
        String mobile = "13912345678";
        AuthApplicationService.SmsSendResult sent = authApp.sendSmsCode(mobile);
        assertNotNull(sent.devCode(), "dev 应透出验证码");
        assertEquals(6, sent.devCode().length());

        AuthApplicationService.LoginResult ok = authApp.loginBySms(mobile, sent.devCode());
        assertNotNull(ok.token());
        // 验证码一次性：再次使用应失败
        assertThrows(BizException.class, () -> authApp.loginBySms(mobile, sent.devCode()));
    }

    @Test
    @Order(3)
    void thirdPartyLoginJitAndIdempotent() {
        AuthApplicationService.LoginResult feishu = authApp.loginByThirdParty(AuthProvider.FEISHU, "feishu-u-001");
        assertNotNull(feishu.token());
        assertEquals("EMPLOYEE", feishu.idType());

        AuthApplicationService.LoginResult dingtalk = authApp.loginByThirdParty(AuthProvider.DINGTALK, "dingtalk-u-001");
        assertNotNull(dingtalk.token());

        // 第二次用同一 unionId 登录应命中原身份（不产生重复账号），仍能登录
        AuthApplicationService.LoginResult again = authApp.loginByThirdParty(AuthProvider.FEISHU, "feishu-u-001");
        assertEquals(feishu.identityId(), again.identityId(), "union_id 归一必须复用同一身份");
    }

    @Test
    @Order(4)
    void userCrudLifecycle() {
        var created = users.createUser("测试用户", "testuser01", "pass123456", "13712345678", null, "org-test");
        assertNotNull(created.id());
        assertEquals("ACTIVE", created.getStatus().name());

        // 账号密码可用新账号登录
        AuthApplicationService.LoginResult login = authApp.loginByPassword("testuser01", "pass123456");
        assertEquals(created.id(), login.identityId());

        // 重复账号被拒
        assertThrows(BizException.class, () ->
                users.createUser("重名用户", "testuser01", "pass123456", null, null, null));

        // 改密码后旧密码失效
        users.changePassword(created.id(), "newpass999");
        assertThrows(BizException.class, () -> authApp.loginByPassword("testuser01", "pass123456"));
        assertNotNull(authApp.loginByPassword("testuser01", "newpass999").token());

        // 停用后不能登录
        users.disableUser(created.id());
        assertThrows(BizException.class, () -> authApp.loginByPassword("testuser01", "newpass999"));
    }
}
