package cn.chenxiky.iam.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 账号凭证 Mapper。 */
@Mapper
public interface UserCredentialMapper extends BaseMapper<UserCredentialEntity> {
}
