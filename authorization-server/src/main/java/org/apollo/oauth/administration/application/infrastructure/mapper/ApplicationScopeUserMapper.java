package org.apollo.oauth.administration.application.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationScopeUser;

/**
 * <p>
 * 应用授权用户 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-03-27
 */
@Mapper
public interface ApplicationScopeUserMapper extends BaseMapper<ApplicationScopeUser> {

}
