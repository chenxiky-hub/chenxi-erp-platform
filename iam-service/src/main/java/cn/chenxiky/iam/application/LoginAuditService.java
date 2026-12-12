package cn.chenxiky.iam.application;

import cn.chenxiky.iam.domain.model.LoginLog;
import cn.chenxiky.iam.domain.repository.LoginLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 登录审计应用服务。
 * 埋点原则：审计写失败不能影响登录主流程（catch 后仅告警日志）——可用性优先于完整性。
 */
@Service
public class LoginAuditService {

    private static final Logger log = LoggerFactory.getLogger(LoginAuditService.class);

    private final LoginLogRepository repository;

    public LoginAuditService(LoginLogRepository repository) {
        this.repository = repository;
    }

    /** 记录成功登录（含 token jti，供踢下线）。 */
    public void recordSuccess(String identityId, String loginName, LoginLog.LoginType type,
                              String tokenJti, HttpServletRequest request) {
        record(LoginLog.success(identityId, loginName, type, ipOf(request), uaOf(request), tokenJti));
    }

    /** 记录失败登录。 */
    public void recordFailure(String identityId, String loginName, LoginLog.LoginType type,
                              String reason, HttpServletRequest request) {
        record(LoginLog.failure(identityId, loginName, type, reason, ipOf(request), uaOf(request)));
    }

    private void record(LoginLog logEntry) {
        try {
            repository.append(logEntry);
        } catch (Exception e) {
            log.warn("登录审计写入失败（不影响登录流程）：{}", e.getMessage());
        }
    }

    /** 分页查询。 */
    public Map<String, Object> query(int pageNum, int pageSize, String loginType,
                                     String identityId, Boolean success) {
        int size = Math.min(Math.max(1, pageSize), 100);
        int num = Math.max(1, pageNum);
        List<LoginLog> page = repository.findPage((num - 1) * size, size, loginType, identityId, success);
        long total = repository.count(loginType, identityId, success);
        return Map.of(
                "rows", page.stream().map(this::toView).toList(),
                "total", total,
                "pageNum", num,
                "pageSize", size);
    }

    private Map<String, Object> toView(LoginLog l) {
        return Map.of(
                "logId", l.getLogId(),
                "identityId", l.getIdentityId() == null ? "" : l.getIdentityId(),
                "loginName", l.getLoginName() == null ? "" : l.getLoginName(),
                "loginType", l.getLoginType().name(),
                "success", l.isSuccess(),
                "failReason", l.getFailReason() == null ? "" : l.getFailReason(),
                "ip", l.getIp() == null ? "" : l.getIp(),
                "loginAt", l.getLoginAt() == null ? "" : l.getLoginAt().toString());
    }

    private static String ipOf(HttpServletRequest request) {
        if (request == null) return null;
        // 网关/穿透场景下优先取真实来源 IP
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static String uaOf(HttpServletRequest request) {
        if (request == null) return null;
        String ua = request.getHeader("User-Agent");
        return ua == null || ua.isBlank() ? null : ua;
    }
}
