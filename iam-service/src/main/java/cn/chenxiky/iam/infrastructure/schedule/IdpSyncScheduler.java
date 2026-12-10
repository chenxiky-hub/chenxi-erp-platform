package cn.chenxiky.iam.infrastructure.schedule;

import cn.chenxiky.iam.application.UserSyncApplicationService;
import cn.chenxiky.iam.domain.model.AuthProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 通讯录定时同步（默认关闭，显式开启 idp.sync.enabled=true 才装配）。
 *
 * <p>与「离职定时对账」同一口径：定时只负责发现差异，真正的禁用/建号统一走
 * 应用服务与 IAM 聚合，不在定时器里写业务规则。手动端点
 * POST /api/users/sync/{provider} 始终可用，不依赖本开关。
 */
@Component
@ConditionalOnProperty(name = "idp.sync.enabled", havingValue = "true")
public class IdpSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(IdpSyncScheduler.class);
    private final UserSyncApplicationService syncService;

    public IdpSyncScheduler(UserSyncApplicationService syncService) {
        this.syncService = syncService;
    }

    @Scheduled(fixedDelayString = "${idp.sync.fixed-delay-ms:3600000}")
    public void syncAll() {
        for (AuthProvider provider : new AuthProvider[]{AuthProvider.FEISHU, AuthProvider.DINGTALK}) {
            try {
                var result = syncService.sync(provider);
                log.info("通讯录同步完成 provider={} mode={} total={} created={} updated={} skipped={}",
                        result.provider(), result.mode(), result.total(),
                        result.created(), result.updated(), result.skipped());
            } catch (Exception e) {
                // 单个渠道失败不影响另一个渠道，也不影响后续调度
                log.warn("通讯录同步失败 provider={}: {}", provider, e.getMessage());
            }
        }
    }
}
