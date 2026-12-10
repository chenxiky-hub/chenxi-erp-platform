package cn.chenxiky.iam.infrastructure.idp;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * IdP HTTP 调用的异常翻译：把第三方 4xx/5xx 与网络异常统一转成
 * {@link IllegalArgumentException}（附带第三方返回的错误描述），
 * 由应用层翻译成业务错误码，避免 RestClientResponseException 冒泡成 500 空响应。
 *
 * <p>这是防腐层的一部分：第三方协议细节（HTTP 状态码、错误体）不泄漏到领域/应用层。
 */
final class IdpHttpSupport {

    private IdpHttpSupport() {}

    static String postJson(RestClient client, String url, Map<String, Object> body, String label) {
        try {
            return client.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            throw new IllegalArgumentException(label + "接口返回错误("
                    + e.getStatusCode().value() + ")：" + e.getResponseBodyAsString());
        } catch (RestClientException e) {
            throw new IllegalArgumentException(label + "服务不可用：" + e.getMessage());
        }
    }

    static String get(RestClient client, String url, String headerName, String headerValue, String label) {
        try {
            return client.get()
                    .uri(url)
                    .header(headerName, headerValue)
                    .retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            throw new IllegalArgumentException(label + "接口返回错误("
                    + e.getStatusCode().value() + ")：" + e.getResponseBodyAsString());
        } catch (RestClientException e) {
            throw new IllegalArgumentException(label + "服务不可用：" + e.getMessage());
        }
    }
}
