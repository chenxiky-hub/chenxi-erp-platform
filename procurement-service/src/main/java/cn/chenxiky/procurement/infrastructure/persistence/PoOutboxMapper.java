package cn.chenxiky.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 采购域 outbox Mapper。 */
@Mapper
public interface PoOutboxMapper extends BaseMapper<PoOutboxEntity> {
}
