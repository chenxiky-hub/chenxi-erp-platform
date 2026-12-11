package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.Role;
import cn.chenxiky.iam.domain.model.RoleStatus;

import java.util.List;
import java.util.Optional;

/** 角色仓储。 */
public interface RoleRepository {

    Role save(Role role);

    Optional<Role> findById(String roleId);

    Optional<Role> findByCode(String roleCode);

    boolean existsByCode(String roleCode);

    List<Role> findAll(RoleStatus status);

    List<String> findMenuIdsByRoleId(String roleId);

    List<Role> findRolesByIdentityId(String identityId);

    List<String> findIdentityIdsByRoleId(String roleId);

    void saveAssignment(cn.chenxiky.iam.domain.model.UserRoleRef ref);

    void deleteAssignment(String identityId, String roleId);

    void deleteById(String roleId);
}
