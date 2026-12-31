package cn.chenxiky.finance.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FinanceOutboxMapper extends BaseMapper<FinanceOutboxEntity> {
}
