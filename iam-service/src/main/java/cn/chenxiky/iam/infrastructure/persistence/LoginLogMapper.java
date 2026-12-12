package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 登录日志 Mapper。 */
@Mapper
public interface LoginLogMapper extends BaseMapper<LoginLogEntity> {
}
