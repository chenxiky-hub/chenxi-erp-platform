package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;
import cn.chenxiky.iam.domain.service.IdpClient;

/**
 * dev 环境的第三方 IdP mock：授权码即模拟 unionId，无需真实企业凭证即可跑通飞书/钉钉登录与 JIT 建账号。
 * 前端传入形如 "feishu-u-001" / "dingtalk-u-001" 的 code，这里翻译成稳定身份。
 * 生产由 HttpIdpClient 替换，领域/应用层无感。
 */
public class MockIdpClient implements IdpClient {

    private final AuthProvider provider;

    public MockIdpClient(AuthProvider provider) {
        if (!provider.isExternal()) throw new IllegalArgumentException("MockIdpClient 仅支持第三方渠道");
        this.provider = provider;
    }

    @Override
    public AuthProvider provider() {
        return provider;
    }

    @Override
    public IdpProfile exchange(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("授权码不能为空");
        }
        String unionId = code.trim();
        String label = provider == AuthProvider.FEISHU ? "飞书" : "钉钉";
        // 手机号可空：第三方登录不强制手机号；demo 里按 unionId 生成合法演示号
        String mobile = "137" + String.format("%08d", Math.abs(unionId.hashCode()) % 100000000L);
        return new IdpProfile(provider, unionId, label + "演示用户-" + unionId, mobile, null);
    }
}
