package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 组织类别 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Mapper
public interface OrganizationGroupConvert {

    OrganizationGroupConvert INSTANCE = Mappers.getMapper(OrganizationGroupConvert.class);

    /**
     * organizationGroupDto转换为OrganizationGroup
     *
     * @param organizationGroupDto 组织类别DTO对象
     * @return OrganizationGroup
     */
    OrganizationGroup convertOrganizationGroup(OrganizationGroupDTO organizationGroupDto);

    /**
     * organizationGroupSaveDto转换为OrganizationGroup
     *
     * @param organizationGroupSaveDto 组织类别保存对象
     * @return OrganizationGroup
     */
    OrganizationGroup convertOrganizationGroup(OrganizationGroupSaveDTO organizationGroupSaveDto);

    /**
     * organizationGroupUpdateDto转换为OrganizationGroup
     *
     * @param organizationGroupUpdateDto 组织类别更新对象
     * @return OrganizationGroup
     */
    OrganizationGroup convertOrganizationGroup(OrganizationGroupUpdateDTO organizationGroupUpdateDto);

    /**
     * OrganizationGroup转换为OrganizationGroupVO
     *
     * @param organizationGroup 组织类别DTO对象
     * @return OrganizationGroupVO
     */
    OrganizationGroupVO convertOrganizationGroupVo(OrganizationGroup organizationGroup);

    /**
     * organizationGroup列表转换为OrganizationGroupVO列表
     *
     * @param organizationGroupList 组织类别列表
     * @return List<OrganizationGroupVO>
     */
    List<OrganizationGroupVO> convertOrganizationGroupVoList(List<OrganizationGroup> organizationGroupList);

    /**
     * 组织类别分页对象转换为OrganizationGroupVO分页对象
     *
     * @param organizationGroupPage 组织类别分页对象
     * @return Page<OrganizationGroupVO>
     */
    Page<OrganizationGroupVO> convertOrganizationGroupVoPage(Page<OrganizationGroup> organizationGroupPage);
}
