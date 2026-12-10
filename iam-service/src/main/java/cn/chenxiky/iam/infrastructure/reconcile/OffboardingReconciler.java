package cn.chenxiky.iam.infrastructure.reconcile;

import cn.chenxiky.iam.application.IdentityApplicationService;
import cn.chenxiky.iam.domain.model.Identity;
import cn.chenxiky.iam.domain.model.IdentityStatus;
import cn.chenxiky.iam.domain.repository.IdentityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 离职定时对账（文档 3.1⑧ 的确定性兜底）。
 * 铁律：定时任务只"发现差异"，执行统一走 IAM 应用服务（领域逻辑不重复）。
 * 事件求时效（离职时即时写黑名单），定时求可靠（漏网的批量补齐）。
 */
@Component
@ConditionalOnProperty(name = "reconcile.offboarding.enabled", havingValue = "true", matchIfMissing = true)
public class OffboardingReconciler {

    private static final Logger log = LoggerFactory.getLogger(OffboardingReconciler.class);

    private final HrSource hrSource;
    private final IdentityRepository identityRepository;
    private final IdentityApplicationService applicationService;

    public OffboardingReconciler(HrSource hrSource,
                                 IdentityRepository identityRepository,
                                 IdentityApplicationService applicationService) {
        this.hrSource = hrSource;
        this.identityRepository = identityRepository;
        this.applicationService = applicationService;
    }

    @Scheduled(fixedDelayString = "${reconcile.offboarding.fixed-delay-ms:60000}", initialDelay = 10000)
    public void reconcile() {
        var terminated = hrSource.terminatedIdentityIds();
        if (terminated.isEmpty()) return;

        int disabled = 0;
        for (Identity identity : identityRepository.findAll()) {
            if (identity.getStatus() == IdentityStatus.ACTIVE && terminated.contains(identity.id())) {
                try {
                    applicationService.disableEmployee(identity.id());
                    disabled++;
                    log.info("offboarding reconciled: disabled {}", identity.id());
                } catch (Exception e) {
                    log.warn("offboarding reconcile failed for {}: {}", identity.id(), e.getMessage());
                }
            }
        }
        if (disabled > 0) log.info("offboarding reconcile done, disabled={}", disabled);
    }
}
