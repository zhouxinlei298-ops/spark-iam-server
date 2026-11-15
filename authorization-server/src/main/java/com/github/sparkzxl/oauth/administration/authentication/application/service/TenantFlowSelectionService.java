package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;

/**
 * <p>
 * 租户Flow选择状态 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
public interface TenantFlowSelectionService {


    /**
     * 租户Flow选择状态分页条件查询
     *
     * @param page                    分页入参
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO分页查询对象
     * @return Page<TenantFlowSelectionVO>
     */
    Page<TenantFlowSelectionVO> page(Page<TenantFlowSelection> page, TenantFlowSelectionDTO tenantFlowSelectionDto);


    /**
     * 租户Flow选择状态集合条件查询
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO查询对象
     * @return List<TenantFlowSelectionVO>
     */
    List<TenantFlowSelectionVO> list(TenantFlowSelectionDTO tenantFlowSelectionDto);


    /**
     * 根据id查询租户Flow选择状态
     *
     * @param id id
     * @return TenantFlowSelectionVO
     */
    TenantFlowSelectionVO getById(Long id);

    /**
     * 新增租户Flow选择状态
     *
     * @param tenantFlowSelectionSaveDto 租户Flow选择状态新增DTO
     * @return boolean
     */
    boolean save(TenantFlowSelectionSaveDTO tenantFlowSelectionSaveDto);


    /**
     * 修改租户Flow选择状态
     *
     * @param tenantFlowSelectionUpdateDto 租户Flow选择状态修改DTO
     * @return boolean
     */
    boolean updateById(TenantFlowSelectionUpdateDTO tenantFlowSelectionUpdateDto);


    /**
     * 根据id删除租户Flow选择状态
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
