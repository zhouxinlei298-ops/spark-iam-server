package com.github.sparkzxl.oauth.administration.principal.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户信息 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
@Mapper
public interface TenantInfoConvert {

    TenantInfoConvert INSTANCE = Mappers.getMapper(TenantInfoConvert.class);

    /**
     * tenantInfoDto转换为TenantInfo
     *
     * @param tenantInfoDto 租户信息DTO对象
     * @return TenantInfo
     */
    TenantInfo convertTenantInfo(TenantInfoDTO tenantInfoDto);

    /**
     * tenantInfoSaveDto转换为TenantInfo
     *
     * @param tenantInfoSaveDto 租户信息保存对象
     * @return TenantInfo
     */
    TenantInfo convertTenantInfo(TenantInfoSaveDTO tenantInfoSaveDto);

    /**
     * tenantInfoUpdateDto转换为TenantInfo
     *
     * @param tenantInfoUpdateDto 租户信息更新对象
     * @return TenantInfo
     */
    TenantInfo convertTenantInfo(TenantInfoUpdateDTO tenantInfoUpdateDto);

    /**
     * TenantInfo转换为TenantInfoVO
     *
     * @param tenantInfo 租户信息DTO对象
     * @return TenantInfoVO
     */
    TenantInfoVO convertTenantInfoVo(TenantInfo tenantInfo);

    /**
     * tenantInfo列表转换为TenantInfoVO列表
     *
     * @param tenantInfoList 租户信息列表
     * @return List<TenantInfoVO>
     */
    List<TenantInfoVO> convertTenantInfoVoList(List<TenantInfo> tenantInfoList);

    /**
     * 租户信息分页对象转换为TenantInfoVO分页对象
     *
     * @param tenantInfoPage 租户信息分页对象
     * @return Page<TenantInfoVO>
     */
    Page<TenantInfoVO> convertTenantInfoVoPage(Page<TenantInfo> tenantInfoPage);
}
