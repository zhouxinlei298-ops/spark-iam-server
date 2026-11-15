package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;

/**
 * <p>
 * 租户Flow执行步骤 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
public interface TenantFlowExecutionService {


    /**
     * 租户Flow执行步骤分页条件查询
     *
     * @param page                    分页入参
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO分页查询对象
     * @return Page<TenantFlowExecutionVO>
     */
    Page<TenantFlowExecutionVO> page(Page<TenantFlowExecution> page, TenantFlowExecutionDTO tenantFlowExecutionDto);


    /**
     * 租户Flow执行步骤集合条件查询
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO查询对象
     * @return List<TenantFlowExecutionVO>
     */
    List<TenantFlowExecutionVO> list(TenantFlowExecutionDTO tenantFlowExecutionDto);


    /**
     * 根据id查询租户Flow执行步骤
     *
     * @param id id
     * @return TenantFlowExecutionVO
     */
    TenantFlowExecutionVO getById(Long id);

    /**
     * 新增租户Flow执行步骤
     *
     * @param tenantFlowExecutionSaveDto 租户Flow执行步骤新增DTO
     * @return boolean
     */
    boolean save(TenantFlowExecutionSaveDTO tenantFlowExecutionSaveDto);


    /**
     * 修改租户Flow执行步骤
     *
     * @param tenantFlowExecutionUpdateDto 租户Flow执行步骤修改DTO
     * @return boolean
     */
    boolean updateById(TenantFlowExecutionUpdateDTO tenantFlowExecutionUpdateDto);


    /**
     * 根据id删除租户Flow执行步骤
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
