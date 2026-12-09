package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.Identity;

import java.util.List;
import java.util.Optional;

/**
 * 领域仓储接口（依赖倒置）：domain 层只认这个接口，实现放在 infrastructure。
 * 这就是 DDD 的"领域层不依赖技术"——换 JPA / MyBatis 不改领域代码。
 */
public interface IdentityRepository {

    Identity save(Identity identity);

    Optional<Identity> findById(String identityId);

    /** 按外部身份查：登录时拿 union_id 查本地 binding，不实时打 IdP。 */
    Optional<Identity> findByIdpExternalId(String idpType, String externalId);

    /** 只读查询：控制台列表用，不承载业务规则。 */
    List<Identity> findAll();
}
