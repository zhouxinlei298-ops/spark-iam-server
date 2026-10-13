package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationAttributeVO;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;


/**
 * <p>
 * 组织属性 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-08-29
 */
public interface OrganizationAttributeService {


    /**
     * 组织属性分页条件查询
     *
     * @param page                      分页入参
     * @param organizationAttributeDto: 组织属性DTO分页查询对象
     * @return Page<OrganizationAttributeVO>
     */
    Page<OrganizationAttributeVO> page(Page<OrganizationAttribute> page, OrganizationAttributeDTO organizationAttributeDto);


    /**
     * 组织属性集合条件查询
     *
     * @param organizationAttributeDto: 组织属性DTO查询对象
     * @return List<OrganizationAttributeVO>
     */
    List<OrganizationAttributeVO> list(OrganizationAttributeDTO organizationAttributeDto);


    /**
     * 根据id查询组织属性
     *
     * @param id id
     * @return OrganizationAttributeVO
     */
    OrganizationAttributeVO getById(Long id);

    /**
     * 新增组织属性
     *
     * @param organizationAttributeSaveDto 组织属性新增DTO
     * @return boolean
     */
    boolean save(OrganizationAttributeSaveDTO organizationAttributeSaveDto);


    /**
     * 修改组织属性
     *
     * @param organizationAttributeUpdateDto 组织属性修改DTO
     * @return boolean
     */
    boolean updateById(OrganizationAttributeUpdateDTO organizationAttributeUpdateDto);


    /**
     * 根据id删除组织属性
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
