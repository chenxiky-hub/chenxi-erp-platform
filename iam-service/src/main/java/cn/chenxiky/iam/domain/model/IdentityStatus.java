package cn.chenxiky.iam.domain.model;

/**
 * 主体状态。对应方案 3.1 ⑧：离职只改 status 不物理删除，保住审计链。
 */
public enum IdentityStatus {
    PROSPECT,          // 潜在供应商，注册即可登录但权限锁在自助区
    PENDING_APPROVAL,  // 待准入审批
    ACTIVE,            // 正常
    DISABLED,          // 离职 / 停用
    LAPSED;            // 长期不活跃

    public boolean canTransact() {
        return this == ACTIVE;
    }
}
