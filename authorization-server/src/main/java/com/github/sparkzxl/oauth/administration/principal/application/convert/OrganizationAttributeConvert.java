package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationAttributeDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationAttributeSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationAttributeUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationAttributeVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationAttribute;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 组织属性 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
@Mapper
public interface OrganizationAttributeConvert {

    OrganizationAttributeConvert INSTANCE = Mappers.getMapper(OrganizationAttributeConvert.class);

    /**
     * organizationAttributeDto转换为OrganizationAttribute
     *
     * @param organizationAttributeDto 组织属性DTO对象
     * @return OrganizationAttribute
     */
    OrganizationAttribute convertOrganizationAttribute(OrganizationAttributeDTO organizationAttributeDto);

    /**
     * organizationAttributeSaveDto转换为OrganizationAttribute
     *
     * @param organizationAttributeSaveDto 组织属性保存对象
     * @return OrganizationAttribute
     */
    OrganizationAttribute convertOrganizationAttribute(OrganizationAttributeSaveDTO organizationAttributeSaveDto);

    /**
     * organizationAttributeUpdateDto转换为OrganizationAttribute
     *
     * @param organizationAttributeUpdateDto 组织属性更新对象
     * @return OrganizationAttribute
     */
    OrganizationAttribute convertOrganizationAttribute(OrganizationAttributeUpdateDTO organizationAttributeUpdateDto);

    /**
     * OrganizationAttribute转换为OrganizationAttributeVO
     *
     * @param organizationAttribute 组织属性DTO对象
     * @return OrganizationAttributeVO
     */
    OrganizationAttributeVO convertOrganizationAttributeVo(OrganizationAttribute organizationAttribute);

    /**
     * organizationAttribute列表转换为OrganizationAttributeVO列表
     *
     * @param organizationAttributeList 组织属性列表
     * @return List<OrganizationAttributeVO>
     */
    List<OrganizationAttributeVO> convertOrganizationAttributeVoList(List<OrganizationAttribute> organizationAttributeList);

    /**
     * 组织属性分页对象转换为OrganizationAttributeVO分页对象
     *
     * @param organizationAttributePage 组织属性分页对象
     * @return Page<OrganizationAttributeVO>
     */
    Page<OrganizationAttributeVO> convertOrganizationAttributeVoPage(Page<OrganizationAttribute> organizationAttributePage);
}
