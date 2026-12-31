package cn.chenxiky.logistics.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LogisticsOutboxMapper extends BaseMapper<LogisticsOutboxEntity> {
}
