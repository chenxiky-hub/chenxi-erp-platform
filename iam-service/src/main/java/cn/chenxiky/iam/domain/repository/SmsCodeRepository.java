package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.SmsCode;

import java.util.Optional;

/**
 * 短信验证码仓储端口：dev 内存实现、prod Redis 实现（带 TTL）。
 * 验证码是一次性短时效数据，不进关系库。
 */
public interface SmsCodeRepository {

    void save(String mobile, SmsCode code);

    Optional<SmsCode> find(String mobile);

    void remove(String mobile);
}
