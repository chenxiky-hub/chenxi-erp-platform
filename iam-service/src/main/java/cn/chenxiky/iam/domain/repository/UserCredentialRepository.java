package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.UserCredential;

import java.util.Optional;

/** 账号密码凭证仓储端口。 */
public interface UserCredentialRepository {

    UserCredential save(UserCredential credential);

    Optional<UserCredential> findByUsername(String username);

    Optional<UserCredential> findByIdentityId(String identityId);

    boolean existsByUsername(String username);
}
