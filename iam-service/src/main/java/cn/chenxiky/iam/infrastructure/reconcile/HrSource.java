package cn.chenxiky.iam.infrastructure.reconcile;

import java.util.Set;

/**
 * HR 主源抽象（单一组织主源原则的读取侧）。
 * 真实场景对接钉钉/飞书通讯录或 HR 系统的离职名单；这里留接口，dev 用空实现。
 */
public interface HrSource {

    /** 返回当前已离职的身份 ID 集合。 */
    Set<String> terminatedIdentityIds();
}
