package org.apollo.oauth.administration.organization.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationScope;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 组织范围 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Mapper
public interface OrganizationScopeConvert {

    OrganizationScopeConvert INSTANCE = Mappers.getMapper(OrganizationScopeConvert.class);

    /**
     * organizationScopeDto转换为OrganizationScope
     *
     * @param organizationScopeDto 组织范围DTO对象
     * @return OrganizationScope
     */
    OrganizationScope convertOrganizationScope(OrganizationScopeDTO organizationScopeDto);

    /**
     * organizationScopeSaveDto转换为OrganizationScope
     *
     * @param organizationScopeSaveDto 组织范围保存对象
     * @return OrganizationScope
     */
    OrganizationScope convertOrganizationScope(OrganizationScopeSaveDTO organizationScopeSaveDto);

    /**
     * OrganizationScope转换为OrganizationScopeVO
     *
     * @param organizationScope 组织范围DTO对象
     * @return OrganizationScopeVO
     */
    OrganizationScopeVO convertOrganizationScopeVo(OrganizationScope organizationScope);

    /**
     * organizationScope列表转换为OrganizationScopeVO列表
     *
     * @param organizationScopeList 组织范围列表
     * @return List<OrganizationScopeVO>
     */
    List<OrganizationScopeVO> convertOrganizationScopeVoList(List<OrganizationScope> organizationScopeList);

    /**
     * 组织范围分页对象转换为OrganizationScopeVO分页对象
     *
     * @param organizationScopePage 组织范围分页对象
     * @return Page<OrganizationScopeVO>
     */
    Page<OrganizationScopeVO> convertorganizationScopeVoPage(Page<OrganizationScope> organizationScopePage);
}
