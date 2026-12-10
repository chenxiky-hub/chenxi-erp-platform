package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.UserCredential;
import cn.chenxiky.iam.domain.repository.UserCredentialRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/** 账号凭证仓储实现：PO ↔ 聚合转换 + upsert。 */
@Repository
public class UserCredentialRepositoryImpl implements UserCredentialRepository {

    private final UserCredentialMapper mapper;

    public UserCredentialRepositoryImpl(UserCredentialMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public UserCredential save(UserCredential credential) {
        LocalDateTime updated = LocalDateTime.ofInstant(credential.updatedAt(), ZoneOffset.UTC);
        UserCredentialEntity row = new UserCredentialEntity(
                credential.identityId(), credential.username(), credential.passwordHash(),
                credential.isEnabled(), updated);
        if (mapper.selectById(credential.identityId()) == null) mapper.insert(row);
        else mapper.updateById(row);
        return credential;
    }

    @Override
    public Optional<UserCredential> findByUsername(String username) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<UserCredentialEntity>lambdaQuery()
                        .eq(UserCredentialEntity::getUsername, username)))
                .map(this::toDomain);
    }

    @Override
    public Optional<UserCredential> findByIdentityId(String identityId) {
        return Optional.ofNullable(mapper.selectById(identityId)).map(this::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return mapper.selectCount(Wrappers.<UserCredentialEntity>lambdaQuery()
                .eq(UserCredentialEntity::getUsername, username)) > 0;
    }

    private UserCredential toDomain(UserCredentialEntity e) {
        Instant updated = e.getUpdatedAt() == null ? Instant.now() : e.getUpdatedAt().toInstant(ZoneOffset.UTC);
        return new UserCredential(e.getIdentityId(), e.getUsername(), e.getPasswordHash(),
                Boolean.TRUE.equals(e.getEnabled()), updated);
    }
}
