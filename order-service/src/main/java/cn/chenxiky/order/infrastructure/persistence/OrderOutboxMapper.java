package cn.chenxiky.order.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderOutboxMapper extends BaseMapper<OrderOutboxEntity> {
}
