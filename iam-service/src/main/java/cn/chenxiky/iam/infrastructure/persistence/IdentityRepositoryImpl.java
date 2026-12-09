package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 领域仓储实现：JPA 实体 ↔ 聚合根 的转换在这里完成。
 * domain 层不知道 JPA 的存在——这就是依赖倒置。
 */
@Repository
public class IdentityRepositoryImpl implements IdentityRepository {

    private final IdentityJpaRepository identityJpa;
    private final IdpBindingJpaRepository bindingJpa;
    private final AccessGrantJpaRepository grantJpa;

    public IdentityRepositoryImpl(IdentityJpaRepository identityJpa,
                                  IdpBindingJpaRepository bindingJpa,
                                  AccessGrantJpaRepository grantJpa) {
        this.identityJpa = identityJpa;
        this.bindingJpa = bindingJpa;
        this.grantJpa = grantJpa;
    }

    @Override
    public Identity save(Identity identity) {
        identityJpa.save(new IdentityEntity(
                identity.id(), identity.getIdType(), identity.getName(), identity.getMobile(),
                identity.getOrgId(), identity.getDeptId(), identity.getStatus()));
        identity.getBindings().forEach(b -> bindingJpa.save(new IdpBindingEntity(
                b.bindingId(), b.identityId(), b.idpType(), b.externalId(), b.externalOrgId())));
        identity.getGrants().forEach(g -> grantJpa.save(new AccessGrantEntity(
                g.grantId(), g.identityId(), g.dataScope().name(), g.operations(),
                g.fieldPolicy(), g.purpose(), g.expireAt(), g.source())));
        return identity;
    }

    @Override
    public Optional<Identity> findById(String identityId) {
        return identityJpa.findByIdentityId(identityId).map(this::toAggregate);
    }

    @Override
    public Optional<Identity> findByIdpExternalId(String idpType, String externalId) {
        return bindingJpa.findByIdpTypeAndExternalId(idpType, externalId)
                .flatMap(b -> identityJpa.findByIdentityId(b.getIdentityId()))
                .map(this::toAggregate);
    }

    @Override
    public List<Identity> findAll() {
        return identityJpa.findAll().stream()
                .map(this::toAggregate)
                .collect(Collectors.toList());
    }

    private Identity toAggregate(IdentityEntity e) {
        Identity identity = new Identity(e.getIdentityId(), e.getIdType(), e.getName(), e.getMobile(),
                e.getOrgId(), e.getDeptId(), e.getStatus());
        bindingJpa.findByIdentityId(e.getIdentityId()).forEach(b ->
                identity.addBinding(new IdpBinding(b.getBindingId(), b.getIdentityId(),
                        b.getIdpType(), b.getExternalId(), b.getExternalOrgId())));
        grantJpa.findByIdentityId(e.getIdentityId()).forEach(g ->
                identity.grant(new AccessGrant(g.getGrantId(), g.getIdentityId(),
                        AccessGrant.DataScope.valueOf(g.getDataScope()), g.getOperations(),
                        g.getFieldPolicy(), g.getPurpose(), g.getExpireAt(), g.getSource())));
        return identity;
    }
}
