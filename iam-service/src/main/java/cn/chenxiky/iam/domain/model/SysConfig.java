package cn.chenxiky.iam.domain.model;

/**
 * 系统参数：key-value 运行时配置（如 sys.title、sys.password.min-length）。
 * built_in 参数不可删除，只能改值。
 */
public class SysConfig {

    private final String configKey;
    private String configName;
    private String configValue;
    private final boolean builtIn;
    private String remark;

    public SysConfig(String configKey, String configName, String configValue,
                     boolean builtIn, String remark) {
        if (configKey == null || configKey.isBlank()) throw new IllegalArgumentException("configKey 不能为空");
        if (configValue == null) throw new IllegalArgumentException("configValue 不能为空");
        this.configKey = configKey;
        this.configName = configName;
        this.configValue = configValue;
        this.builtIn = builtIn;
        this.remark = remark;
    }

    public String getConfigKey() { return configKey; }
    public String getConfigName() { return configName; }
    public String getConfigValue() { return configValue; }
    public boolean isBuiltIn() { return builtIn; }
    public String getRemark() { return remark; }

    public void update(String configName, String configValue, String remark) {
        if (configName != null && !configName.isBlank()) this.configName = configName;
        if (configValue != null && !configValue.isBlank()) this.configValue = configValue;
        if (remark != null) this.remark = remark;
    }
}
