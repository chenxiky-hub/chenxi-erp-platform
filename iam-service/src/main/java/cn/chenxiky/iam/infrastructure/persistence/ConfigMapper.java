package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 系统参数 Mapper。 */
@Mapper
public interface ConfigMapper extends BaseMapper<ConfigEntity> {
}
