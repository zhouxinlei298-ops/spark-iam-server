package com.github.sparkzxl.oauth.administration.platform.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户邮件配置 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Mapper
public interface TenantEmailConfigConvert {

    TenantEmailConfigConvert INSTANCE = Mappers.getMapper(TenantEmailConfigConvert.class);

    /**
     * tenantEmailConfigDto转换为TenantEmailConfig
     *
     * @param tenantEmailConfigDto 租户邮件配置DTO对象
     * @return TenantEmailConfig
     */
    TenantEmailConfig convertTenantEmailConfig(TenantEmailConfigDTO tenantEmailConfigDto);

    /**
     * tenantEmailConfigSaveDto转换为TenantEmailConfig
     *
     * @param tenantEmailConfigSaveDto 租户邮件配置保存对象
     * @return TenantEmailConfig
     */
    TenantEmailConfig convertTenantEmailConfig(TenantEmailConfigSaveDTO tenantEmailConfigSaveDto);

    /**
     * tenantEmailConfigUpdateDto转换为TenantEmailConfig
     *
     * @param tenantEmailConfigUpdateDto 租户邮件配置更新对象
     * @return TenantEmailConfig
     */
    TenantEmailConfig convertTenantEmailConfig(TenantEmailConfigUpdateDTO tenantEmailConfigUpdateDto);

    /**
     * TenantEmailConfig转换为TenantEmailConfigVO
     *
     * @param tenantEmailConfig 租户邮件配置DTO对象
     * @return TenantEmailConfigVO
     */
    TenantEmailConfigVO convertTenantEmailConfigVo(TenantEmailConfig tenantEmailConfig);

    /**
     * tenantEmailConfig列表转换为TenantEmailConfigVO列表
     *
     * @param tenantEmailConfigList 租户邮件配置列表
     * @return List<TenantEmailConfigVO>
     */
    List<TenantEmailConfigVO> convertTenantEmailConfigVoList(List<TenantEmailConfig> tenantEmailConfigList);

    /**
     * 租户邮件配置分页对象转换为TenantEmailConfigVO分页对象
     *
     * @param tenantEmailConfigPage 租户邮件配置分页对象
     * @return Page<TenantEmailConfigVO>
     */
    Page<TenantEmailConfigVO> convertTenantEmailConfigVoPage(Page<TenantEmailConfig> tenantEmailConfigPage);
}
