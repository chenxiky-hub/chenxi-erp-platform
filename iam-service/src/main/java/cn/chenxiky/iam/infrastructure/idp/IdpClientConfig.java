package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.service.IdpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 按 profile 注册 IdP 客户端：
 * dev → mock（无需企业凭证），prod → 真实 OAuth2 HTTP 客户端。
 * 应用层注入 Map<AuthProvider, IdpClient>，按渠道路由，不感知 profile。
 */
@Configuration
public class IdpClientConfig {

    @Bean
    @Profile("dev")
    public List<IdpClient> mockIdpClients() {
        return List.of(
                new MockIdpClient(AuthProvider.FEISHU),
                new MockIdpClient(AuthProvider.DINGTALK));
    }

    @Bean
    @Profile("prod")
    public List<IdpClient> httpIdpClients(
            HttpFeishuIdpClient feishu, HttpDingtalkIdpClient dingtalk) {
        return List.of(feishu, dingtalk);
    }

    @Bean
    public Map<AuthProvider, IdpClient> idpClientMap(List<IdpClient> clients) {
        return clients.stream().collect(Collectors.toMap(IdpClient::provider, Function.identity()));
    }
}
