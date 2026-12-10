package cn.chenxiky.iam.interfaces;

import cn.chenxiky.common.web.exception.BizException;
import cn.chenxiky.common.web.result.R;
import cn.chenxiky.iam.application.UserSyncApplicationService;
import cn.chenxiky.iam.domain.model.AuthProvider;
import org.springframework.web.bind.annotation.*;

/**
 * 通讯录同步接口：手动触发飞书 / 钉钉组织架构用户同步（需认证）。
 * 定时任务由 idp.sync.enabled 单独控制，本端点始终可用。
 */
@RestController
@RequestMapping("/api/users/sync")
public class IdpSyncController {

    private final UserSyncApplicationService syncService;

    public IdpSyncController(UserSyncApplicationService syncService) {
        this.syncService = syncService;
    }

    @PostMapping("/{provider}")
    public R<UserSyncApplicationService.SyncResult> sync(@PathVariable("provider") String provider) {
        return R.ok(syncService.sync(parseProvider(provider)));
    }

    private AuthProvider parseProvider(String raw) {
        if ("feishu".equalsIgnoreCase(raw)) return AuthProvider.FEISHU;
        if ("dingtalk".equalsIgnoreCase(raw)) return AuthProvider.DINGTALK;
        throw new BizException(400, "不支持的同步渠道：" + raw);
    }
}
