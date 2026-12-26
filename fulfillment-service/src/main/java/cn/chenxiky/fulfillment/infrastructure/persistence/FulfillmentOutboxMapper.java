package cn.chenxiky.fulfillment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FulfillmentOutboxMapper extends BaseMapper<FulfillmentOutboxEntity> {
}
