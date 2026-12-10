package cn.chenxiky.iam.application;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 通讯录同步链路（mock 模式）：幂等、不产生重复账号、两渠道互不干扰。
 * 断言设计成与测试执行顺序无关（同一 context 内 H2 数据共享）。
 */
@SpringBootTest
@ActiveProfiles("dev")
class IdpSyncIntegrationTest {

    @Autowired UserSyncApplicationService syncService;
    @Autowired AuthApplicationService authApp;
    @Autowired IdentityRepository identityRepository;

    @Test
    void mockModeAuthorizeUrl_returnsMockMarker() {
        var result = authApp.authorizeUrl(AuthProvider.FEISHU, null);
        assertEquals("mock", result.mode());
        assertNull(result.authorizeUrl());
        assertNull(result.state());
    }

    @Test
    void syncFeishu_isIdempotent_andKeepsLocalStatus() {
        // 第一次：无论此前是否已有演示账号，都会对齐主数据
        syncService.sync(AuthProvider.FEISHU);
        // 第二次：三条都已存在且资料无变化，全部跳过，不产生重复账号
        var second = syncService.sync(AuthProvider.FEISHU);
        assertEquals(3, second.total());
        assertEquals(0, second.created());
        assertEquals(3, second.skipped());

        Identity zhangsan = identityRepository
                .findByIdpExternalId("feishu", "fs-sync-001").orElseThrow();
        assertEquals("飞书同步-张三", zhangsan.getName());
        assertEquals("dept-001", zhangsan.getOrgId());
        assertEquals("ACTIVE", zhangsan.getStatus().name());
        assertEquals(1, zhangsan.getBindings().size());
        assertEquals(1, zhangsan.getGrants().size());
    }

    @Test
    void syncDingtalk_usesItsOwnProviderNamespace() {
        // 两个渠道都同步，避免依赖本类其他测试的执行顺序
        syncService.sync(AuthProvider.FEISHU);
        var result = syncService.sync(AuthProvider.DINGTALK);
        assertEquals(3, result.total());
        assertTrue(identityRepository.findByIdpExternalId("dingtalk", "dt-sync-001").isPresent());
        // 飞书与钉钉同批次也不会串号
        assertNotEquals(
                identityRepository.findByIdpExternalId("feishu", "fs-sync-001").orElseThrow().id(),
                identityRepository.findByIdpExternalId("dingtalk", "dt-sync-001").orElseThrow().id());
    }

    @Test
    void thirdPartyLogin_reusesSyncedIdentity() {
        syncService.sync(AuthProvider.FEISHU);
        var login = authApp.loginByThirdParty(AuthProvider.FEISHU, "fs-sync-001");
        assertNotNull(login.token());
        // 关键：第三方登录复用同步建的身份，不产生第二个账号
        String syncedId = identityRepository
                .findByIdpExternalId("feishu", "fs-sync-001").orElseThrow().id();
        assertEquals(syncedId, login.identityId());
    }
}
