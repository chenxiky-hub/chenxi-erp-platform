package cn.chenxiky.iam.infrastructure.reconcile;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 配置驱动的 HR 离职名单（演示/过渡用）。
 * 生产应替换为对接 HR 系统的实现（走防腐层翻译外部数据）。
 */
@Component
public class ConfiguredHrSource implements HrSource {

    private final Set<String> terminated;

    public ConfiguredHrSource(@Value("${hr.terminated-ids:}") String ids) {
        this.terminated = ids.isBlank()
                ? Collections.emptySet()
                : Arrays.stream(ids.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    @Override
    public Set<String> terminatedIdentityIds() {
        return terminated;
    }
}
