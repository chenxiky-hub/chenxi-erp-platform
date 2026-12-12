package cn.chenxiky.iam.application;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.iam.domain.model.SysConfig;
import cn.chenxiky.iam.domain.repository.ConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 参数应用服务：系统 key-value 配置 CRUD。 */
@Service
public class ConfigApplicationService {

    private final ConfigRepository configRepository;

    public ConfigApplicationService(ConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    /** 参数列表（keyword 模糊匹配 key/name/value）。 */
    public List<SysConfig> listConfigs(String keyword) {
        return configRepository.findAll().stream()
                .filter(c -> keyword == null || keyword.isBlank()
                        || c.getConfigKey().contains(keyword.trim())
                        || c.getConfigName().contains(keyword.trim())
                        || c.getConfigValue().contains(keyword.trim()))
                .toList();
    }

    /** 全量（兼容旧调用）。 */
    public List<SysConfig> listConfigs() {
        return listConfigs(null);
    }

    /** 按 key 取值（业务代码高频调用，不存在返回 null 而非抛错）。 */
    public String valueOf(String configKey) {
        return configRepository.findByKey(configKey).map(SysConfig::getConfigValue).orElse(null);
    }

    public SysConfig getConfig(String configKey) {
        return configRepository.findByKey(configKey)
                .orElseThrow(() -> new BizException(404, "参数不存在：" + configKey));
    }

    @Transactional
    public SysConfig createConfig(String configKey, String configName, String configValue, String remark) {
        if (configRepository.findByKey(configKey).isPresent()) {
            throw new BizException(409, "参数键已存在：" + configKey);
        }
        return configRepository.save(new SysConfig(configKey, configName, configValue, false, remark));
    }

    @Transactional
    public SysConfig updateConfig(String configKey, String configName, String configValue, String remark) {
        SysConfig config = getConfig(configKey);
        config.update(configName, configValue, remark);
        return configRepository.save(config);
    }

    @Transactional
    public void deleteConfig(String configKey) {
        SysConfig config = getConfig(configKey);
        if (config.isBuiltIn()) {
            throw new BizException(409, "内置参数不可删除：" + configKey);
        }
        configRepository.deleteByKey(configKey);
    }
}
