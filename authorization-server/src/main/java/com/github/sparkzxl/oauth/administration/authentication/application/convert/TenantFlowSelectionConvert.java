package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionSaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantFlowSelectionVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户Flow选择状态 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Mapper
public interface TenantFlowSelectionConvert {

    TenantFlowSelectionConvert INSTANCE = Mappers.getMapper(TenantFlowSelectionConvert.class);

    /**
     * tenantFlowSelectionDto转换为TenantFlowSelection
     *
     * @param tenantFlowSelectionDto 租户Flow选择状态DTO对象
     * @return TenantFlowSelection
     */
    TenantFlowSelection convertTenantFlowSelection(TenantFlowSelectionDTO tenantFlowSelectionDto);

    /**
     * tenantFlowSelectionSaveDto转换为TenantFlowSelection
     *
     * @param tenantFlowSelectionSaveDto 租户Flow选择状态保存对象
     * @return TenantFlowSelection
     */
    TenantFlowSelection convertTenantFlowSelection(TenantFlowSelectionSaveDTO tenantFlowSelectionSaveDto);

    /**
     * tenantFlowSelectionUpdateDto转换为TenantFlowSelection
     *
     * @param tenantFlowSelectionUpdateDto 租户Flow选择状态更新对象
     * @return TenantFlowSelection
     */
    TenantFlowSelection convertTenantFlowSelection(TenantFlowSelectionUpdateDTO tenantFlowSelectionUpdateDto);

    /**
     * TenantFlowSelection转换为TenantFlowSelectionVO
     *
     * @param tenantFlowSelection 租户Flow选择状态DTO对象
     * @return TenantFlowSelectionVO
     */
    TenantFlowSelectionVO convertTenantFlowSelectionVo(TenantFlowSelection tenantFlowSelection);

    /**
     * tenantFlowSelection列表转换为TenantFlowSelectionVO列表
     *
     * @param tenantFlowSelectionList 租户Flow选择状态列表
     * @return List<TenantFlowSelectionVO>
     */
    List<TenantFlowSelectionVO> convertTenantFlowSelectionVoList(List<TenantFlowSelection> tenantFlowSelectionList);

    /**
     * 租户Flow选择状态分页对象转换为TenantFlowSelectionVO分页对象
     *
     * @param tenantFlowSelectionPage 租户Flow选择状态分页对象
     * @return Page<TenantFlowSelectionVO>
     */
    Page<TenantFlowSelectionVO> convertTenantFlowSelectionVoPage(Page<TenantFlowSelection> tenantFlowSelectionPage);
}
