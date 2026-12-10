package cn.chenxiky.iam.domain;

import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.service.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 新增认证模型的领域规则测试：账号密码凭证、短信验证码的一次性/有效期/尝试次数。
 * 不启动 Spring，密码哈希用测试桩。
 */
class AuthModelTest {

    /** 测试用哈希器：明文前缀模拟，专注验证领域逻辑而非 BCrypt 本身。 */
    private final PasswordHasher hasher = new PasswordHasher() {
        @Override public String hash(String raw) { return "hash(" + raw + ")"; }
        @Override public boolean matches(String raw, String hashed) { return hash(raw).equals(hashed); }
    };

    @Test
    void credentialVerifyAndChange() {
        UserCredential c = UserCredential.create("id-1", "alice", "secret123", hasher);
        assertTrue(c.verify("secret123", hasher));
        assertFalse(c.verify("wrong", hasher));

        c.changePassword("newpass456", hasher);
        assertFalse(c.verify("secret123", hasher), "改密后旧密码失效");
        assertTrue(c.verify("newpass456", hasher));
    }

    @Test
    void disabledCredentialCannotLogin() {
        UserCredential c = UserCredential.create("id-2", "bob", "secret123", hasher);
        c.disable();
        assertFalse(c.verify("secret123", hasher), "禁用账号即使密码正确也不放行");
        c.enable();
        assertTrue(c.verify("secret123", hasher));
    }

    @Test
    void weakPasswordRejected() {
        assertThrows(IllegalArgumentException.class, () ->
                UserCredential.create("id-3", "eve", "123", hasher), "密码少于 6 位应拒绝");
    }

    @Test
    void smsCodeOneTimeUse() {
        Instant now = Instant.now();
        SmsCode code = new SmsCode("13800000000", "123456", now, now.plusSeconds(300));
        assertTrue(code.verify("123456", now));
        code.markUsed();
        assertFalse(code.verify("123456", now), "已使用的验证码不能再次通过");
    }

    @Test
    void smsCodeExpired() {
        Instant past = Instant.now().minusSeconds(400);
        SmsCode code = new SmsCode("13800000000", "123456", past, past.plusSeconds(300));
        assertFalse(code.verify("123456", Instant.now()), "过期验证码必须拒绝");
    }

    @Test
    void smsCodeAttemptLimit() {
        Instant now = Instant.now();
        SmsCode code = new SmsCode("13800000000", "123456", now, now.plusSeconds(300));
        for (int i = 0; i < SmsCode.MAX_ATTEMPTS; i++) code.verify("000000", now);
        assertFalse(code.verify("123456", now), "超过尝试次数即使密码正确也拒绝");
    }

    @Test
    void idpProfileRequiresExternalId() {
        assertThrows(IllegalArgumentException.class, () ->
                new IdpProfile(AuthProvider.FEISHU, " ", "name", null, null));
        IdpProfile ok = new IdpProfile(AuthProvider.DINGTALK, "union-1", "张三", "13800000000", "org-1");
        assertEquals("union-1", ok.externalId());
    }
}
