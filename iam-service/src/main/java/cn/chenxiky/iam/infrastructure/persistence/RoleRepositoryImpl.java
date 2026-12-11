package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.event.RoleMenusChangedEvent;
import cn.chenxiky.iam.domain.model.Role;
import cn.chenxiky.iam.domain.model.RoleStatus;
import cn.chenxiky.iam.domain.repository.OutboxRepository;
import cn.chenxiky.iam.domain.repository.RoleRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 角色仓储实现：PO ↔ 聚合转换 + 关联表维护 + 菜单变更事件落 outbox。 */
@Repository
public class RoleRepositoryImpl implements RoleRepository {

    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final UserRoleMapper userRoleMapper;
    private final OutboxRepository outbox;

    public RoleRepositoryImpl(RoleMapper roleMapper, RoleMenuMapper roleMenuMapper,
                              UserRoleMapper userRoleMapper, OutboxRepository outbox) {
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.userRoleMapper = userRoleMapper;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public Role save(Role role) {
        RoleEntity row = toEntity(role);
        if (roleMapper.selectById(role.id()) == null) {
            row.setCreatedAt(LocalDateTime.now());
            roleMapper.insert(row);
        } else {
            row.setUpdatedAt(LocalDateTime.now());
            roleMapper.updateById(row);
        }
        // 关联表整体替换（幂等）
        roleMenuMapper.delete(Wrappers.<RoleMenuEntity>lambdaQuery()
                .eq(RoleMenuEntity::getRoleId, role.id()));
        for (String menuId : role.getMenuIds()) {
            roleMenuMapper.insert(new RoleMenuEntity(role.id(), menuId, LocalDateTime.now()));
        }
        // 菜单授权变更事件 → outbox（事务内，业务与事件原子）
        role.pullEvents().stream()
                .filter(e -> e instanceof RoleMenusChangedEvent)
                .map(e -> (RoleMenusChangedEvent) e)
                .forEach(e -> outbox.append(role.id(), e, String.format(
                        "{\"roleId\":\"%s\",\"roleCode\":\"%s\",\"occurredAt\":\"%s\"}",
                        e.roleId(), e.roleCode(), e.occurredAt())));
        return role;
    }

    @Override
    public Optional<Role> findById(String roleId) {
        return Optional.ofNullable(roleMapper.selectById(roleId)).map(this::toDomain);
    }

    @Override
    public Optional<Role> findByCode(String roleCode) {
        return Optional.ofNullable(roleMapper.selectOne(Wrappers.<RoleEntity>lambdaQuery()
                        .eq(RoleEntity::getRoleCode, roleCode)))
                .map(this::toDomain);
    }

    @Override
    public boolean existsByCode(String roleCode) {
        return roleMapper.selectCount(Wrappers.<RoleEntity>lambdaQuery()
                .eq(RoleEntity::getRoleCode, roleCode)) > 0;
    }

    @Override
    public List<Role> findAll(RoleStatus status) {
        return roleMapper.selectList(Wrappers.<RoleEntity>lambdaQuery()
                        .eq(status != null, RoleEntity::getStatus, status == null ? null : status.code())
                        .orderByAsc(RoleEntity::getRoleSort))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public List<String> findMenuIdsByRoleId(String roleId) {
        return roleMenuMapper.selectList(Wrappers.<RoleMenuEntity>lambdaQuery()
                        .eq(RoleMenuEntity::getRoleId, roleId))
                .stream().map(RoleMenuEntity::getMenuId).toList();
    }

    @Override
    public List<Role> findRolesByIdentityId(String identityId) {
        List<String> roleIds = userRoleMapper.selectList(Wrappers.<UserRoleEntity>lambdaQuery()
                        .eq(UserRoleEntity::getIdentityId, identityId))
                .stream().map(UserRoleEntity::getRoleId).toList();
        if (roleIds.isEmpty()) return List.of();
        return roleMapper.selectBatchIds(roleIds).stream().map(this::toDomain).toList();
    }

    @Override
    public List<String> findIdentityIdsByRoleId(String roleId) {
        return userRoleMapper.selectList(Wrappers.<UserRoleEntity>lambdaQuery()
                        .eq(UserRoleEntity::getRoleId, roleId))
                .stream().map(UserRoleEntity::getIdentityId).toList();
    }

    @Override
    @Transactional
    public void deleteById(String roleId) {
        roleMenuMapper.delete(Wrappers.<RoleMenuEntity>lambdaQuery()
                .eq(RoleMenuEntity::getRoleId, roleId));
        userRoleMapper.delete(Wrappers.<UserRoleEntity>lambdaQuery()
                .eq(UserRoleEntity::getRoleId, roleId));
        roleMapper.deleteById(roleId);
    }

    @Override
    public void saveAssignment(cn.chenxiky.iam.domain.model.UserRoleRef ref) {
        Long exists = userRoleMapper.selectCount(Wrappers.<UserRoleEntity>lambdaQuery()
                .eq(UserRoleEntity::getIdentityId, ref.identityId())
                .eq(UserRoleEntity::getRoleId, ref.roleId()));
        if (exists == 0) {
            userRoleMapper.insert(new UserRoleEntity(ref.identityId(), ref.roleId(),
                    LocalDateTime.now()));
        }
    }

    @Override
    public void deleteAssignment(String identityId, String roleId) {
        userRoleMapper.delete(Wrappers.<UserRoleEntity>lambdaQuery()
                .eq(UserRoleEntity::getIdentityId, identityId)
                .eq(UserRoleEntity::getRoleId, roleId));
    }

    private RoleEntity toEntity(Role role) {
        RoleEntity e = new RoleEntity();
        e.setRoleId(role.id());
        e.setRoleCode(role.getRoleCode());
        e.setRoleName(role.getRoleName());
        e.setRoleSort(role.getRoleSort());
        e.setStatus(role.getStatus().code());
        e.setRemark(role.getRemark());
        e.setBuiltIn(role.isBuiltIn());
        return e;
    }

    private Role toDomain(RoleEntity e) {
        Role role = new Role(e.getRoleId(), e.getRoleCode(), e.getRoleName(),
                e.getRoleSort() == null ? 0 : e.getRoleSort(),
                RoleStatus.of(e.getStatus()), e.getRemark(),
                Boolean.TRUE.equals(e.getBuiltIn()));
        role.loadMenus(findMenuIdsByRoleId(e.getRoleId()));
        return role;
    }
}
