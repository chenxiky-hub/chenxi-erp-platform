package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 外部身份绑定 Mapper。 */
@Mapper
public interface IdpBindingMapper extends BaseMapper<IdpBindingEntity> {
}
