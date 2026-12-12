package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.ConfigApplicationService;
import cn.chenxiky.iam.domain.model.SysConfig;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 系统参数接口：key-value 配置 CRUD + 按 key 取值。 */
@RestController
@RequestMapping("/api/configs")
public class ConfigController {

    private final ConfigApplicationService configApp;

    public ConfigController(ConfigApplicationService configApp) {
        this.configApp = configApp;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERM_system:config:list') or hasAuthority('ROLE_ADMIN')")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false) String keyword) {
        return R.ok(configApp.listConfigs(keyword).stream().map(this::toView).toList());
    }

    @GetMapping("/{configKey}")
    public R<Map<String, Object>> get(@PathVariable String configKey) {
        return R.ok(toView(configApp.getConfig(configKey)));
    }

    /** 业务代码高频取值端点：不存在时 data 为 null（不抛 404）。 */
    @GetMapping("/{configKey}/value")
    public R<String> value(@PathVariable String configKey) {
        return R.ok(configApp.valueOf(configKey));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERM_system:config:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        SysConfig config = configApp.createConfig(
                (String) body.get("configKey"), (String) body.get("configName"),
                (String) body.get("configValue"), (String) body.get("remark"));
        return R.ok(toView(config));
    }

    @PutMapping("/{configKey}")
    @PreAuthorize("hasAuthority('PERM_system:config:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Map<String, Object>> update(@PathVariable String configKey,
                                         @RequestBody Map<String, Object> body) {
        SysConfig config = configApp.updateConfig(configKey,
                (String) body.get("configName"), (String) body.get("configValue"),
                (String) body.get("remark"));
        return R.ok(toView(config));
    }

    @DeleteMapping("/{configKey}")
    @PreAuthorize("hasAuthority('PERM_system:config:edit') or hasAuthority('ROLE_ADMIN')")
    public R<Void> delete(@PathVariable String configKey) {
        configApp.deleteConfig(configKey);
        return R.ok(null);
    }

    private Map<String, Object> toView(SysConfig c) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("configKey", c.getConfigKey());
        view.put("configName", c.getConfigName());
        view.put("configValue", c.getConfigValue());
        view.put("builtIn", c.isBuiltIn());
        view.put("remark", c.getRemark() == null ? "" : c.getRemark());
        return view;
    }
}
