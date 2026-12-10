package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** identity 主表 Mapper。CRUD 继承 BaseMapper，条件查询用 QueryWrapper。 */
@Mapper
public interface IdentityMapper extends BaseMapper<IdentityEntity> {
}
