package cn.chenxiky.iam.domain.model;

/**
 * 外部身份绑定：一个 Identity 多条 binding（1:N），多条绑定 ≠ 多个用户。
 * 对外唯一键 (idpType, externalId)，防串号。
 */
public record IdpBinding(
        String bindingId,
        String identityId,
        String idpType,        // dingtalk / feishu / local
        String externalId,     // union_id 优先，手机号兜底
        String externalOrgId
) {
}
