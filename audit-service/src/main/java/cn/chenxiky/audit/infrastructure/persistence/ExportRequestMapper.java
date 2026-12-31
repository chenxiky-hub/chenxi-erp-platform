package cn.chenxiky.audit.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ExportRequestMapper extends BaseMapper<ExportRequestEntity> {
}
