package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowDefinitionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户Flow定义 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface TenantFlowDefinitionConvert {

    TenantFlowDefinitionConvert INSTANCE = Mappers.getMapper(TenantFlowDefinitionConvert.class);

    /**
     * tenantFlowDefinitionDto转换为TenantFlowDefinition
     *
     * @param tenantFlowDefinitionDto 租户Flow定义DTO对象
     * @return TenantFlowDefinition
     */
    TenantFlowDefinition convertTenantFlowDefinition(TenantFlowDefinitionDTO tenantFlowDefinitionDto);

    /**
     * tenantFlowDefinitionSaveDto转换为TenantFlowDefinition
     *
     * @param tenantFlowDefinitionSaveDto 租户Flow定义保存对象
     * @return TenantFlowDefinition
     */
    TenantFlowDefinition convertTenantFlowDefinition(TenantFlowDefinitionSaveDTO tenantFlowDefinitionSaveDto);

    /**
     * tenantFlowDefinitionUpdateDto转换为TenantFlowDefinition
     *
     * @param tenantFlowDefinitionUpdateDto 租户Flow定义更新对象
     * @return TenantFlowDefinition
     */
    TenantFlowDefinition convertTenantFlowDefinition(TenantFlowDefinitionUpdateDTO tenantFlowDefinitionUpdateDto);

    /**
     * TenantFlowDefinition转换为TenantFlowDefinitionVO
     *
     * @param tenantFlowDefinition 租户Flow定义DTO对象
     * @return TenantFlowDefinitionVO
     */
    TenantFlowDefinitionVO convertTenantFlowDefinitionVo(TenantFlowDefinition tenantFlowDefinition);

    /**
     * tenantFlowDefinition列表转换为TenantFlowDefinitionVO列表
     *
     * @param tenantFlowDefinitionList 租户Flow定义列表
     * @return List<TenantFlowDefinitionVO>
     */
    List<TenantFlowDefinitionVO> convertTenantFlowDefinitionVoList(List<TenantFlowDefinition> tenantFlowDefinitionList);

    /**
     * 租户Flow定义分页对象转换为TenantFlowDefinitionVO分页对象
     *
     * @param tenantFlowDefinitionPage 租户Flow定义分页对象
     * @return Page<TenantFlowDefinitionVO>
     */
    Page<TenantFlowDefinitionVO> convertTenantFlowDefinitionVoPage(Page<TenantFlowDefinition> tenantFlowDefinitionPage);
}
