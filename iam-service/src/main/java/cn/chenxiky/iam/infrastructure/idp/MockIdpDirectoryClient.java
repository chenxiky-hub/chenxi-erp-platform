package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpDirectoryClient;

import java.util.List;

/**
 * dev / mock 模式的通讯录数据源：返回固定演示用户，用于验证「同步 → 幂等落库」链路。
 * 切换 idp.mode=real 后由 Http*DirectoryClient 替换，应用层无感。
 */
public class MockIdpDirectoryClient implements IdpDirectoryClient {

    private final AuthProvider provider;

    public MockIdpDirectoryClient(AuthProvider provider) {
        if (!provider.isExternal()) throw new IllegalArgumentException("仅支持第三方渠道");
        this.provider = provider;
    }

    @Override
    public AuthProvider provider() {
        return provider;
    }

    @Override
    public List<IdpProfile> fetchAll() {
        String prefix = provider == AuthProvider.FEISHU ? "fs" : "dt";
        String label = provider == AuthProvider.FEISHU ? "飞书" : "钉钉";
        // 手机号按渠道区分段位：模拟「不同自然人在不同渠道」——同号跨渠道会触发主数据归一（同一人挂双 binding）
        String mobilePrefix = provider == AuthProvider.FEISHU ? "138" : "139";
        return List.of(
                new IdpProfile(provider, prefix + "-sync-001", label + "同步-张三", mobilePrefix + "0000001", "dept-001"),
                new IdpProfile(provider, prefix + "-sync-002", label + "同步-李四", mobilePrefix + "0000002", "dept-001"),
                new IdpProfile(provider, prefix + "-sync-003", label + "同步-王五", mobilePrefix + "0000003", "dept-002")
        );
    }
}
