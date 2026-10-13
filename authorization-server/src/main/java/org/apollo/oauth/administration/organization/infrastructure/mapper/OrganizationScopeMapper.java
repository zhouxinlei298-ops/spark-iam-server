package org.apollo.oauth.administration.organization.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationScope;

/**
 * <p>
 * 组织范围 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Mapper
public interface OrganizationScopeMapper extends BaseMapper<OrganizationScope> {
    /**
     * 删除组织ID。
     *
     * @param organizationIds 组织ID集合
     */
    @InterceptorIgnore(tenantLine = "true")
    @Delete("<script>DELETE FROM sys_organization_scope WHERE organization_id IN "
            + "<foreach collection='organizationIds' item='organizationId' open='(' separator=',' close=')'>"
            + "#{organizationId}</foreach></script>")
    void deleteByOrganizationIds(@Param("organizationIds") List<Long> organizationIds);

}
