package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** Outbox Mapper。 */
@Mapper
public interface OutboxMapper extends BaseMapper<OutboxEntity> {
}
