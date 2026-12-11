package cn.chenxiky.iam.domain.model;

import java.time.Instant;

/** 用户-角色分配（值对象）：分配/撤销时即时撤销 token，重新登录生效。 */
public record UserRoleRef(String identityId, String roleId, Instant grantedAt) {

    public UserRoleRef(String identityId, String roleId) {
        this(identityId, roleId, Instant.now());
    }
}
