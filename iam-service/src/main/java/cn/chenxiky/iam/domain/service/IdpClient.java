package cn.chenxiky.iam.domain.service;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.model.IdpProfile;

/**
 * 第三方 IdP 端口（防腐层）：把飞书/钉钉的授权码换取用户信息，并翻译成领域能懂的 IdpProfile。
 *
 * <p>实现两种模式：
 * <ul>
 *   <li>mock：dev 环境用固定授权码映射演示身份，无需真实企业应用凭证即可跑通；</li>
 *   <li>http：生产环境走真实 OAuth2 授权码流程（飞书 /authen/v1/access_token、钉钉 /v1.0/oauth2/userAccessToken）。</li>
 * </ul>
 * 具体用哪种由 profile 与配置决定，领域与应用层无感。
 */
public interface IdpClient {

    AuthProvider provider();

    /**
     * 用授权码换取归一化身份。
     *
     * @param code 第三方回调带回的授权码（mock 模式下为演示码）
     * @return 归一化身份资料
     * @throws IllegalArgumentException 授权码无效或第三方返回错误
     */
    IdpProfile exchange(String code);

    /**
     * 构造第三方授权页地址（真实 OAuth2 模式用）。
     *
     * <p>mock 模式返回 null，表示无需跳转、由前端直接传演示授权码。
     * state 由应用层统一生成并做一次性校验，防腐层只负责拼 URL。
     *
     * @param redirectUri 回调地址（为空时用应用配置的 redirect-uri）
     * @param state       一次性 CSRF 状态串
     * @return 授权页 URL，或 null（mock 模式）
     */
    default String authorizeUrl(String redirectUri, String state) {
        return null;
    }
}
