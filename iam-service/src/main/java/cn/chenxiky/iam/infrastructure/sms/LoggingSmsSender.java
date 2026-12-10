package cn.chenxiky.iam.infrastructure.sms;

import cn.chenxiky.iam.domain.service.SmsSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * dev 短信发送器：把验证码打到日志，并把验证码放进返回体供演示。
 * 生产必须换成真实网关实现（@Profile("prod")），禁止把验证码透出到响应。
 */
@Component
@Profile("dev")
public class LoggingSmsSender implements SmsSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingSmsSender.class);

    @Value("${sms.dev.expose-code:true}")
    private boolean exposeCode;

    @Override
    public void sendLoginCode(String mobile, String code) {
        log.info("[DEV SMS] 登录验证码 mobile={} code={}（生产环境不会打印/透出）", mobile, code);
    }

    @Override
    public boolean exposeCode() {
        return exposeCode;
    }
}
