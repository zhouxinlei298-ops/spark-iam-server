package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 组织 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Mapper
public interface OrganizationConvert {

    OrganizationConvert INSTANCE = Mappers.getMapper(OrganizationConvert.class);

    /**
     * organizationDto转换为Organization
     *
     * @param organizationDto 组织DTO对象
     * @return Organization
     */
    Organization convertOrganization(OrganizationDTO organizationDto);

    /**
     * organizationSaveDto转换为Organization
     *
     * @param organizationSaveDto 组织保存对象
     * @return Organization
     */
    Organization convertOrganization(OrganizationSaveDTO organizationSaveDto);

    /**
     * organizationUpdateDto转换为Organization
     *
     * @param organizationUpdateDto 组织更新对象
     * @return Organization
     */
    Organization convertOrganization(OrganizationUpdateDTO organizationUpdateDto);

    /**
     * Organization转换为OrganizationVO
     *
     * @param organization 组织DTO对象
     * @return OrganizationVO
     */
    OrganizationVO convertOrganizationVo(Organization organization);

    /**
     * organization列表转换为OrganizationVO列表
     *
     * @param organizationList 组织列表
     * @return List<OrganizationVO>
     */
    List<OrganizationVO> convertOrganizationVoList(List<Organization> organizationList);

    /**
     * 组织分页对象转换为OrganizationVO分页对象
     *
     * @param page 组织分页对象
     * @return Page<OrganizationVO>
     */
    Page<OrganizationVO> convertOrganizationVoPage(Page<Organization> page);

    /**
     * 转换为OrganizationTree
     *
     * @param organization 组织
     * @return OrganizationTree
     */
    OrganizationTree convertOrganizationTree(Organization organization);

    /**
     * 转换为OrganizationTree列表
     *
     * @param organizationList 组织列表
     * @return List<OrganizationTree>
     */
    List<OrganizationTree> convertOrganizationTreeList(List<Organization> organizationList);

    /**
     * 转换组织信息。
     *
     * @param organization 组织参数
     * @return 处理结果
     */
    OrganizationInfo convertOrganizationInfo(Organization organization);

    /**
     * 转换为OrganizationInfo列表
     *
     * @param organizationList 组织列表
     * @return List<OrganizationInfo>
     */
    List<OrganizationInfo> convertOrganizationInfoList(List<Organization> organizationList);
}
