package cn.chenxiky.iam.domain.service;

import cn.chenxiky.iam.domain.model.AuthProvider;

/**
 * OAuth2 state 一次性存储端口：防 CSRF + 防授权码重放。
 *
 * <p>真实授权码流程要求：跳转授权页前生成 state 并保存，回调时校验后立刻消费。
 * state 与 provider 绑定、带 TTL、只能消费一次。dev 用内存实现，prod 用 Redis，
 * 领域/应用层只认这个接口。
 */
public interface OAuthStateStore {

    /** 生成并保存一次性 state，返回 state 值。 */
    String issue(AuthProvider provider);

    /**
     * 校验并消费 state：有效（存在、未过期、provider 匹配）返回 true 并删除；
     * 不存在 / 已过期 / 已被消费返回 false。
     */
    boolean consume(AuthProvider provider, String state);
}
