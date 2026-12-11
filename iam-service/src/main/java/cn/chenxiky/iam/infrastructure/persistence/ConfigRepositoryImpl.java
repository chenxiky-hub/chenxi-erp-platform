package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.SysConfig;
import cn.chenxiky.iam.domain.repository.ConfigRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 系统参数仓储实现。 */
@Repository
public class ConfigRepositoryImpl implements ConfigRepository {

    private final ConfigMapper mapper;

    public ConfigRepositoryImpl(ConfigMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SysConfig save(SysConfig config) {
        ConfigEntity e = toEntity(config);
        if (mapper.selectById(config.getConfigKey()) == null) {
            e.setUpdatedAt(LocalDateTime.now());
            mapper.insert(e);
        } else {
            e.setUpdatedAt(LocalDateTime.now());
            mapper.updateById(e);
        }
        return config;
    }

    @Override
    public Optional<SysConfig> findByKey(String configKey) {
        return Optional.ofNullable(mapper.selectById(configKey)).map(this::toDomain);
    }

    @Override
    public List<SysConfig> findAll() {
        return mapper.selectList(Wrappers.<ConfigEntity>lambdaQuery()
                        .orderByAsc(ConfigEntity::getConfigKey))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteByKey(String configKey) {
        mapper.deleteById(configKey);
    }

    private ConfigEntity toEntity(SysConfig c) {
        ConfigEntity e = new ConfigEntity();
        e.setConfigKey(c.getConfigKey());
        e.setConfigName(c.getConfigName());
        e.setConfigValue(c.getConfigValue());
        e.setBuiltIn(c.isBuiltIn());
        e.setRemark(c.getRemark());
        return e;
    }

    private SysConfig toDomain(ConfigEntity e) {
        return new SysConfig(e.getConfigKey(), e.getConfigName(), e.getConfigValue(),
                Boolean.TRUE.equals(e.getBuiltIn()), e.getRemark());
    }
}
