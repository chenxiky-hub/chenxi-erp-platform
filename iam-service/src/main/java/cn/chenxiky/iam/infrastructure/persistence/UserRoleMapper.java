package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 用户-角色分配 Mapper。 */
@Mapper
public interface UserRoleMapper extends BaseMapper<UserRoleEntity> {
}
