package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 授权授予 Mapper。 */
@Mapper
public interface AccessGrantMapper extends BaseMapper<AccessGrantEntity> {
}
