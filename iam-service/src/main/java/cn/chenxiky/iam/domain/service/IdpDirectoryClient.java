package cn.chenxiky.iam.domain.service;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;

import java.util.List;

/**
 * 通讯录同步端口（防腐层）：从飞书 / 钉钉组织架构拉取全量用户，
 * 翻译成领域统一的 {@link IdpProfile}，供用户同步用例幂等落库。
 *
 * <p>与 {@link IdpClient} 的区别：IdpClient 面向「单人授权码登录」，
 * 本端口面向「组织级主数据同步」，需要 app 级凭证与通讯录读权限。
 * 领域与应用层不感知第三方分页、token 与字段差异。
 */
public interface IdpDirectoryClient {

    AuthProvider provider();

    /**
     * 拉取全量用户（内部分页，最多返回配置上限，避免一次拉爆内存）。
     *
     * @return 归一化用户资料列表，永不为 null
     * @throws IllegalStateException 凭证缺失或第三方接口返回错误
     */
    List<IdpProfile> fetchAll();
}
