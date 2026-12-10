package cn.chenxiky.iam.infrastructure.sms;

import cn.chenxiky.iam.domain.service.SmsSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * prod 短信发送器：调用短信网关 HTTP 接口。接入时把 url/appKey 换成实际厂商配置即可。
 * 验证码绝不写日志、不进响应体。
 */
@Component
@Profile("prod")
public class HttpSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(HttpSmsSender.class);

    private final RestClient client;
    private final String endpoint;

    public HttpSmsSender(@Value("${sms.gateway.url:}") String endpoint) {
        this.client = RestClient.create();
        this.endpoint = endpoint;
    }

    @Override
    public void sendLoginCode(String mobile, String code) {
        if (endpoint == null || endpoint.isBlank()) {
            log.warn("短信网关未配置 sms.gateway.url，验证码不下发");
            return;
        }
        client.post().uri(endpoint)
                .body(java.util.Map.of("mobile", mobile, "code", code, "template", "login"))
                .retrieve().toBodilessEntity();
    }
}
