package cn.chenxiky.iam.domain.model;

import java.time.Instant;

/**
 * AccessGrant：有时效的授权授予（方案 3.1 五维策略的落地）。
 *
 * <p>五维 = 数据范围 × 操作权限 × 字段策略 × 用途绑定 × 时效。
 * 这里用扁平字段承载，新增主体类型不改业务代码。
 */
public record AccessGrant(
        String grantId,
        String identityId,
        DataScope dataScope,
        String operations,     // 逗号分隔：read,write,approve,export
        String fieldPolicy,    // full / masked / aggregate
        String purpose,        // business / audit / reconcile
        Instant expireAt,
        String source          // 审批单 ID / 注册来源，可回溯
) {
    public enum DataScope {
        DEPT,       // 本部门
        TENANT,     // 指定租户（vendor_id / org_id）
        GLOBAL_READ,// 跨租户只读（审计方）
        GLOBAL;     // 全局

        public boolean allowsWrite() {
            return this != GLOBAL_READ;
        }
    }

    public boolean isExpired(Instant now) {
        return expireAt != null && !now.isBefore(expireAt);
    }

    public boolean allows(String operation, Instant now) {
        if (isExpired(now)) {
            return false;
        }
        return operations != null && operations.contains(operation);
    }
}
