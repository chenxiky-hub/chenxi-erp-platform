package cn.chenxiky.iam.domain.repository;

import cn.chenxiky.iam.domain.model.LoginLog;

import java.util.List;

/** 登录日志仓储（只写 + 分页查询）。 */
public interface LoginLogRepository {

    void append(LoginLog log);

    /**
     * 分页查询。
     * @param offset 偏移（页码 × 页大小）
     * @param limit  页大小
     * @param loginType 登录方式筛选（null=全部）
     * @param identityId 身份筛选（null=全部）
     * @param success 结果筛选（null=全部）
     */
    List<LoginLog> findPage(int offset, int limit, String loginType, String identityId, Boolean success);

    /** 总数（同条件）。 */
    long count(String loginType, String identityId, Boolean success);
}
