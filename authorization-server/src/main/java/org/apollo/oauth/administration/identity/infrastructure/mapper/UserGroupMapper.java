package org.apollo.oauth.administration.identity.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserGroup;

/**
 * <p>
 * 用户组 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-16
 */
@Mapper
public interface UserGroupMapper extends BaseMapper<UserGroup> {

}
