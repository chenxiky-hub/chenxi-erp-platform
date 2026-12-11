package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.Menu;

import java.util.List;
import java.util.Optional;

/** 菜单仓储。 */
public interface MenuRepository {

    Menu save(Menu menu);

    Optional<Menu> findById(String menuId);

    List<Menu> findAll();

    List<Menu> findByParentId(String parentId);

    boolean existsByPerm(String perms);

    List<Menu> findMenusByIdentityId(String identityId);

    List<Menu> findMenusByRoleId(String roleId);

    List<String> findMenuIdsByRoleId(String roleId);

    boolean hasChildren(String menuId);

    void deleteById(String menuId);
}
