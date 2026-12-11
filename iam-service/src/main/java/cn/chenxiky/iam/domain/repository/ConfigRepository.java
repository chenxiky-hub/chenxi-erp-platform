package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.SysConfig;

import java.util.List;
import java.util.Optional;

/** 系统参数仓储。 */
public interface ConfigRepository {

    SysConfig save(SysConfig config);

    Optional<SysConfig> findByKey(String configKey);

    List<SysConfig> findAll();

    void deleteByKey(String configKey);
}
