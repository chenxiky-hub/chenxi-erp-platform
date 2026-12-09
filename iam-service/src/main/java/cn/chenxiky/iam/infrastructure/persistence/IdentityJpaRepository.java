package cn.chenxiky.iam.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IdentityJpaRepository extends JpaRepository<IdentityEntity, String> {
    Optional<IdentityEntity> findByIdentityId(String identityId);
}

@Repository
interface IdpBindingJpaRepository extends JpaRepository<IdpBindingEntity, String> {
    Optional<IdpBindingEntity> findByIdpTypeAndExternalId(String idpType, String externalId);
    List<IdpBindingEntity> findByIdentityId(String identityId);
}

@Repository
interface AccessGrantJpaRepository extends JpaRepository<AccessGrantEntity, String> {
    List<AccessGrantEntity> findByIdentityId(String identityId);
}
