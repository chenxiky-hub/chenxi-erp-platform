package cn.chenxiky.product.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductOutboxMapper extends BaseMapper<ProductOutboxEntity> {
}
