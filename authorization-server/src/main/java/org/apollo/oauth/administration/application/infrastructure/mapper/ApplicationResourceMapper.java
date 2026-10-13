package org.apollo.oauth.administration.application.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationResource;

/**
 * <p>
 * 应用菜单资源 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Mapper
public interface ApplicationResourceMapper extends BaseMapper<ApplicationResource> {

}
