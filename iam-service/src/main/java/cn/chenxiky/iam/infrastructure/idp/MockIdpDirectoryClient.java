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
        return List.of(
                new IdpProfile(provider, prefix + "-sync-001", label + "同步-张三", "13800000001", "dept-001"),
                new IdpProfile(provider, prefix + "-sync-002", label + "同步-李四", "13800000002", "dept-001"),
                new IdpProfile(provider, prefix + "-sync-003", label + "同步-王五", "13800000003", "dept-002")
        );
    }
}
