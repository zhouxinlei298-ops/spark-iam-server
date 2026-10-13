package org.apollo.oauth.administration.organization.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationGroup;

/**
 * <p>
 * 组织类别 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Mapper
public interface OrganizationGroupMapper extends BaseMapper<OrganizationGroup> {

}
