package com.github.sparkzxl.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户SSO策略 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Mapper
public interface TenantSsoPolicyConvert {

    TenantSsoPolicyConvert INSTANCE = Mappers.getMapper(TenantSsoPolicyConvert.class);

    /**
     * tenantSsoPolicyDto转换为TenantSsoPolicy
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO对象
     * @return TenantSsoPolicy
     */
    TenantSsoPolicy convertTenantSsoPolicy(TenantSsoPolicyDTO tenantSsoPolicyDto);

    /**
     * tenantSsoPolicySaveDto转换为TenantSsoPolicy
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略保存对象
     * @return TenantSsoPolicy
     */
    TenantSsoPolicy convertTenantSsoPolicy(TenantSsoPolicySaveDTO tenantSsoPolicySaveDto);

    /**
     * tenantSsoPolicyUpdateDto转换为TenantSsoPolicy
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略更新对象
     * @return TenantSsoPolicy
     */
    TenantSsoPolicy convertTenantSsoPolicy(TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto);

    /**
     * TenantSsoPolicy转换为TenantSsoPolicyVO
     *
     * @param tenantSsoPolicy 租户SSO策略DTO对象
     * @return TenantSsoPolicyVO
     */
    TenantSsoPolicyVO convertTenantSsoPolicyVo(TenantSsoPolicy tenantSsoPolicy);

    /**
     * tenantSsoPolicy列表转换为TenantSsoPolicyVO列表
     *
     * @param tenantSsoPolicyList 租户SSO策略列表
     * @return List<TenantSsoPolicyVO>
     */
    List<TenantSsoPolicyVO> convertTenantSsoPolicyVoList(List<TenantSsoPolicy> tenantSsoPolicyList);

    /**
     * 租户SSO策略分页对象转换为TenantSsoPolicyVO分页对象
     *
     * @param tenantSsoPolicyPage 租户SSO策略分页对象
     * @return Page<TenantSsoPolicyVO>
     */
    Page<TenantSsoPolicyVO> convertTenantSsoPolicyVoPage(Page<TenantSsoPolicy> tenantSsoPolicyPage);
}
