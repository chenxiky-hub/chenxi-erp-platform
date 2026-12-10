package cn.chenxiky.iam.domain.model;

/**
 * 第三方身份资料的归一化结果（防腐层产物）。
 * IdpClient 把飞书/钉钉各自的响应翻译成这个统一结构，领域与应用层只认它，
 * 不感知第三方字段差异。externalId 取 unionId 优先，保证跨应用/跨组织稳定。
 */
public record IdpProfile(
        AuthProvider provider,
        String externalId,
        String name,
        String mobile,
        String externalOrgId
) {
    public IdpProfile {
        if (provider == null || !provider.isExternal()) {
            throw new IllegalArgumentException("IdpProfile 仅用于第三方渠道");
        }
        if (externalId == null || externalId.isBlank()) {
            throw new IllegalArgumentException("第三方外部标识（unionId）不能为空");
        }
    }
}
