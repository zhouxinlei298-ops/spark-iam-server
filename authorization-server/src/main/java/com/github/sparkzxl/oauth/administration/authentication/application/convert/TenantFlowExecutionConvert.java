package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowExecutionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户Flow执行步骤 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface TenantFlowExecutionConvert {

    TenantFlowExecutionConvert INSTANCE = Mappers.getMapper(TenantFlowExecutionConvert.class);

    /**
     * tenantFlowExecutionDto转换为TenantFlowExecution
     *
     * @param tenantFlowExecutionDto 租户Flow执行步骤DTO对象
     * @return TenantFlowExecution
     */
    TenantFlowExecution convertTenantFlowExecution(TenantFlowExecutionDTO tenantFlowExecutionDto);

    /**
     * tenantFlowExecutionSaveDto转换为TenantFlowExecution
     *
     * @param tenantFlowExecutionSaveDto 租户Flow执行步骤保存对象
     * @return TenantFlowExecution
     */
    TenantFlowExecution convertTenantFlowExecution(TenantFlowExecutionSaveDTO tenantFlowExecutionSaveDto);

    /**
     * tenantFlowExecutionUpdateDto转换为TenantFlowExecution
     *
     * @param tenantFlowExecutionUpdateDto 租户Flow执行步骤更新对象
     * @return TenantFlowExecution
     */
    TenantFlowExecution convertTenantFlowExecution(TenantFlowExecutionUpdateDTO tenantFlowExecutionUpdateDto);

    /**
     * TenantFlowExecution转换为TenantFlowExecutionVO
     *
     * @param tenantFlowExecution 租户Flow执行步骤DTO对象
     * @return TenantFlowExecutionVO
     */
    TenantFlowExecutionVO convertTenantFlowExecutionVo(TenantFlowExecution tenantFlowExecution);

    /**
     * tenantFlowExecution列表转换为TenantFlowExecutionVO列表
     *
     * @param tenantFlowExecutionList 租户Flow执行步骤列表
     * @return List<TenantFlowExecutionVO>
     */
    List<TenantFlowExecutionVO> convertTenantFlowExecutionVoList(List<TenantFlowExecution> tenantFlowExecutionList);

    /**
     * 租户Flow执行步骤分页对象转换为TenantFlowExecutionVO分页对象
     *
     * @param tenantFlowExecutionPage 租户Flow执行步骤分页对象
     * @return Page<TenantFlowExecutionVO>
     */
    Page<TenantFlowExecutionVO> convertTenantFlowExecutionVoPage(Page<TenantFlowExecution> tenantFlowExecutionPage);
}
