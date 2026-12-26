package cn.chenxiky.inventory.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InventoryOutboxMapper extends BaseMapper<InventoryOutboxEntity> {
}
