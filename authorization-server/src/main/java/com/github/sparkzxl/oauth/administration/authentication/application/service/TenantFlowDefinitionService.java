package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;

/**
 * <p>
 * 租户Flow定义 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
public interface TenantFlowDefinitionService {


    /**
     * 租户Flow定义分页条件查询
     *
     * @param page                     分页入参
     * @param tenantFlowDefinitionDto 租户Flow定义DTO分页查询对象
     * @return Page<TenantFlowDefinitionVO>
     */
    Page<TenantFlowDefinitionVO> page(Page<TenantFlowDefinition> page, TenantFlowDefinitionDTO tenantFlowDefinitionDto);


    /**
     * 租户Flow定义集合条件查询
     *
     * @param tenantFlowDefinitionDto 租户Flow定义DTO查询对象
     * @return List<TenantFlowDefinitionVO>
     */
    List<TenantFlowDefinitionVO> list(TenantFlowDefinitionDTO tenantFlowDefinitionDto);


    /**
     * 根据id查询租户Flow定义
     *
     * @param id id
     * @return TenantFlowDefinitionVO
     */
    TenantFlowDefinitionVO getById(Long id);

    /**
     * 新增租户Flow定义
     *
     * @param tenantFlowDefinitionSaveDto 租户Flow定义新增DTO
     * @return boolean
     */
    boolean save(TenantFlowDefinitionSaveDTO tenantFlowDefinitionSaveDto);


    /**
     * 修改租户Flow定义
     *
     * @param tenantFlowDefinitionUpdateDto 租户Flow定义修改DTO
     * @return boolean
     */
    boolean updateById(TenantFlowDefinitionUpdateDTO tenantFlowDefinitionUpdateDto);


    /**
     * 根据id删除租户Flow定义
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
