package cn.chenxiky.iam.domain.model;

/** 四类主体：内部员工 / 供应商等关联方 / 审计方 / 系统服务。 */
public enum IdType {
    EMPLOYEE,   // 内部员工，钉钉 SSO
    PARTNER,    // 供应商 / 三方仓 / 货代，挂 vendor_id
    AUDITOR,    // 审计方，跨租户只读
    SERVICE;    // Agent / 定时任务，最小权限
}
