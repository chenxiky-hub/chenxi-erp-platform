package cn.chenxiky.planning.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PlanningOutboxMapper extends BaseMapper<PlanningOutboxEntity> {
}
