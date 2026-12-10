package cn.chenxiky.iam.domain.service;

/**
 * 短信发送端口。dev 用日志打印验证码，prod 接真实短信网关。
 * 应用服务只依赖这个接口，不感知具体厂商。
 */
public interface SmsSender {
    /** 发送登录验证码。 */
    void sendLoginCode(String mobile, String code);

    /** 是否允许把验证码回给调用方（仅 dev 演示为 true；生产恒 false）。 */
    default boolean exposeCode() {
        return false;
    }
}
