package cn.chenxiky.iam.infrastructure.idp;

import cn.chenxiky.iam.domain.model.AuthProvider;
import cn.chenxiky.iam.domain.service.IdpClient;
import cn.chenxiky.iam.domain.service.IdpDirectoryClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * IdP 防腐层装配：由 {@code idp.mode} 统一决定 mock / real，与 Spring profile 解耦。
 *
 * <p>- mock（默认）：无需企业凭证，本地可完整跑通登录与同步链路；
 * <p>- real：走真实 OAuth2 授权页 + 通讯录 API，需配置 app 凭证与公网回调地址。
 *
 * <p>应用层注入按渠道索引的 Map，不感知模式差异。
 */
@Configuration
@EnableConfigurationProperties(IdpProperties.class)
public class IdpClientConfig {

    @Bean("idpClientMap")
    public Map<AuthProvider, IdpClient> idpClientMap(IdpProperties props, ObjectMapper mapper) {
        List<IdpClient> clients = props.isReal()
                ? List.of(new HttpFeishuIdpClient(mapper, props.getFeishu()),
                          new HttpDingtalkIdpClient(mapper, props.getDingtalk()))
                : List.of(new MockIdpClient(AuthProvider.FEISHU),
                          new MockIdpClient(AuthProvider.DINGTALK));
        return clients.stream().collect(Collectors.toMap(IdpClient::provider, Function.identity()));
    }

    @Bean("idpDirectoryClientMap")
    public Map<AuthProvider, IdpDirectoryClient> idpDirectoryClientMap(
            IdpProperties props, ObjectMapper mapper) {
        Map<AuthProvider, IdpDirectoryClient> clients = props.isReal()
                ? Map.of(
                    AuthProvider.FEISHU, new HttpFeishuDirectoryClient(
                            mapper, props.getFeishu(),
                            props.getSync().getFeishuDepartmentId(), props.getSync().getMaxUsers()),
                    AuthProvider.DINGTALK, new HttpDingtalkDirectoryClient(
                            mapper, props.getDingtalk(),
                            props.getSync().getDingtalkDeptId(), props.getSync().getMaxUsers()))
                : Map.of(
                    AuthProvider.FEISHU, new MockIdpDirectoryClient(AuthProvider.FEISHU),
                    AuthProvider.DINGTALK, new MockIdpDirectoryClient(AuthProvider.DINGTALK));
        return clients;
    }
}
