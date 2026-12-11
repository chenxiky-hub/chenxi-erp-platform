package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 角色-菜单授权 Mapper。 */
@Mapper
public interface RoleMenuMapper extends BaseMapper<RoleMenuEntity> {
}
