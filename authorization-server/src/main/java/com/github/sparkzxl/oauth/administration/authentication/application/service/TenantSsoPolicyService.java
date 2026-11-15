package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantSsoPolicyVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;

/**
 * <p>
 * 租户SSO策略 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface TenantSsoPolicyService {


    /**
     * 租户SSO策略分页条件查询
     *
     * @param page                分页入参
     * @param tenantSsoPolicyDto 租户SSO策略DTO分页查询对象
     * @return Page<TenantSsoPolicyVO>
     */
    Page<TenantSsoPolicyVO> page(Page<TenantSsoPolicy> page, TenantSsoPolicyDTO tenantSsoPolicyDto);


    /**
     * 租户SSO策略集合条件查询
     *
     * @param tenantSsoPolicyDto 租户SSO策略DTO查询对象
     * @return List<TenantSsoPolicyVO>
     */
    List<TenantSsoPolicyVO> list(TenantSsoPolicyDTO tenantSsoPolicyDto);


    /**
     * 根据id查询租户SSO策略
     *
     * @param id id
     * @return TenantSsoPolicyVO
     */
    TenantSsoPolicyVO getById(Long id);

    /**
     * 新增租户SSO策略
     *
     * @param tenantSsoPolicySaveDto 租户SSO策略新增DTO
     * @return boolean
     */
    boolean save(TenantSsoPolicySaveDTO tenantSsoPolicySaveDto);


    /**
     * 修改租户SSO策略
     *
     * @param tenantSsoPolicyUpdateDto 租户SSO策略修改DTO
     * @return boolean
     */
    boolean updateById(TenantSsoPolicyUpdateDTO tenantSsoPolicyUpdateDto);


    /**
     * 根据id删除租户SSO策略
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
