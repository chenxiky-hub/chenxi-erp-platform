package cn.chenxiky.iam.infrastructure.persistence;

import cn.chenxiky.iam.domain.model.LoginLog;
import cn.chenxiky.iam.domain.repository.LoginLogRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 登录日志仓储实现。 */
@Repository
public class LoginLogRepositoryImpl implements LoginLogRepository {

    private final LoginLogMapper mapper;

    public LoginLogRepositoryImpl(LoginLogMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void append(LoginLog log) {
        LoginLogEntity e = new LoginLogEntity();
        e.setLogId(log.getLogId());
        e.setIdentityId(log.getIdentityId());
        e.setLoginName(log.getLoginName());
        e.setLoginType(log.getLoginType().name());
        e.setSuccess(log.isSuccess());
        e.setFailReason(log.getFailReason());
        e.setIp(log.getIp());
        e.setUserAgent(log.getUserAgent() == null ? null
                : log.getUserAgent().length() > 500 ? log.getUserAgent().substring(0, 500) : log.getUserAgent());
        e.setTokenJti(log.getTokenJti());
        e.setLoginAt(LocalDateTime.ofInstant(log.getLoginAt(), ZoneOffset.UTC));
        mapper.insert(e);
    }

    @Override
    public List<LoginLog> findPage(int offset, int limit, String loginType, String identityId, Boolean success) {
        return mapper.selectList(Wrappers.<LoginLogEntity>lambdaQuery()
                        .eq(loginType != null && !loginType.isBlank(), LoginLogEntity::getLoginType, loginType)
                        .eq(identityId != null && !identityId.isBlank(), LoginLogEntity::getIdentityId, identityId)
                        .eq(success != null, LoginLogEntity::getSuccess, success)
                        .orderByDesc(LoginLogEntity::getLoginAt)
                        .last("LIMIT " + Math.max(1, limit) + " OFFSET " + Math.max(0, offset)))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public long count(String loginType, String identityId, Boolean success) {
        return mapper.selectCount(Wrappers.<LoginLogEntity>lambdaQuery()
                .eq(loginType != null && !loginType.isBlank(), LoginLogEntity::getLoginType, loginType)
                .eq(identityId != null && !identityId.isBlank(), LoginLogEntity::getIdentityId, identityId)
                .eq(success != null, LoginLogEntity::getSuccess, success));
    }

    private LoginLog toDomain(LoginLogEntity e) {
        return new LoginLog(e.getLogId(), e.getIdentityId(), e.getLoginName(),
                LoginLog.LoginType.valueOf(e.getLoginType()),
                Boolean.TRUE.equals(e.getSuccess()), e.getFailReason(), e.getIp(), e.getUserAgent(),
                e.getTokenJti(),
                e.getLoginAt() == null ? null : e.getLoginAt().toInstant(ZoneOffset.UTC));
    }
}
