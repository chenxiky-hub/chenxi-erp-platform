package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.*;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 领域仓储实现：PO ↔ 聚合根 的转换在这里完成。
 * domain 层不知道持久化技术的存在——这就是依赖倒置（从 JPA 迁到 MyBatis-Plus 不影响领域层）。
 */
@Repository
public class IdentityRepositoryImpl implements IdentityRepository {

    private final IdentityMapper identityMapper;
    private final IdpBindingMapper bindingMapper;
    private final AccessGrantMapper grantMapper;

    public IdentityRepositoryImpl(IdentityMapper identityMapper,
                                  IdpBindingMapper bindingMapper,
                                  AccessGrantMapper grantMapper) {
        this.identityMapper = identityMapper;
        this.bindingMapper = bindingMapper;
        this.grantMapper = grantMapper;
    }

    @Override
    public Identity save(Identity identity) {
        IdentityEntity row = new IdentityEntity(
                identity.id(), identity.getIdType(), identity.getName(), identity.getMobile(),
                identity.getOrgId(), identity.getDeptId(), identity.getStatus());
        // 保持 JPA save 的 upsert 语义：存在则更新，否则插入。
        // disable/grant 用例会用 save 更新已存在身份，纯 insert 会主键冲突。
        if (identityMapper.selectById(identity.id()) == null) {
            identityMapper.insert(row);
        } else {
            identityMapper.updateById(row);
        }
        identity.getBindings().forEach(b -> {
            var entity = new IdpBindingEntity(b.bindingId(), b.identityId(), b.idpType(), b.externalId(), b.externalOrgId());
            if (bindingMapper.selectById(b.bindingId()) == null) bindingMapper.insert(entity);
            else bindingMapper.updateById(entity);
        });
        identity.getGrants().forEach(g -> {
            var entity = new AccessGrantEntity(g.grantId(), g.identityId(), g.dataScope().name(), g.operations(),
                    g.fieldPolicy(), g.purpose(), g.expireAt(), g.source());
            if (grantMapper.selectById(g.grantId()) == null) grantMapper.insert(entity);
            else grantMapper.updateById(entity);
        });
        return identity;
    }

    @Override
    public Optional<Identity> findById(String identityId) {
        return Optional.ofNullable(identityMapper.selectById(identityId)).map(this::toAggregate);
    }

    @Override
    public Optional<Identity> findByIdpExternalId(String idpType, String externalId) {
        var binding = bindingMapper.selectOne(Wrappers.<IdpBindingEntity>lambdaQuery()
                .eq(IdpBindingEntity::getIdpType, idpType)
                .eq(IdpBindingEntity::getExternalId, externalId));
        if (binding == null) return Optional.empty();
        return Optional.ofNullable(identityMapper.selectById(binding.getIdentityId())).map(this::toAggregate);
    }

    @Override
    public List<Identity> findAll() {
        return identityMapper.selectList(null).stream().map(this::toAggregate).collect(Collectors.toList());
    }

    private Identity toAggregate(IdentityEntity e) {
        Identity identity = new Identity(e.getIdentityId(), e.getIdType(), e.getName(), e.getMobile(),
                e.getOrgId(), e.getDeptId(), e.getStatus());
        bindingMapper.selectList(Wrappers.<IdpBindingEntity>lambdaQuery()
                        .eq(IdpBindingEntity::getIdentityId, e.getIdentityId()))
                .forEach(b -> identity.addBinding(new IdpBinding(b.getBindingId(), b.getIdentityId(),
                        b.getIdpType(), b.getExternalId(), b.getExternalOrgId())));
        grantMapper.selectList(Wrappers.<AccessGrantEntity>lambdaQuery()
                        .eq(AccessGrantEntity::getIdentityId, e.getIdentityId()))
                .forEach(g -> identity.grant(new AccessGrant(g.getGrantId(), g.getIdentityId(),
                        AccessGrant.DataScope.valueOf(g.getDataScope()), g.getOperations(),
                        g.getFieldPolicy(), g.getPurpose(), g.getExpireAt(), g.getSource())));
        return identity;
    }
}
