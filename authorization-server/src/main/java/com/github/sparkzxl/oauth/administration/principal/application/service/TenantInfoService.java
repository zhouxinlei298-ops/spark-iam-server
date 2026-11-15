package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;

/**
 * <p>
 * 租户信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
public interface TenantInfoService {


    /**
     * 租户信息分页条件查询
     *
     * @param page           分页入参
     * @param tenantInfoDto 租户信息DTO分页查询对象
     * @return Page<TenantInfoVO>
     */
    Page<TenantInfoVO> page(Page<TenantInfo> page, TenantInfoDTO tenantInfoDto);


    /**
     * 租户信息集合条件查询
     *
     * @param tenantInfoDto 租户信息DTO查询对象
     * @return List<TenantInfoVO>
     */
    List<TenantInfoVO> list(TenantInfoDTO tenantInfoDto);


    /**
     * 根据id查询租户信息
     *
     * @param id id
     * @return TenantInfoVO
     */
    TenantInfoVO getById(Long id);

    /**
     * 使用分步向导契约初始化新租户。
     *
     * @param tenantInfoSaveDto 租户初始化对象
     * @return boolean
     */
    boolean bootstrap(TenantInfoSaveDTO tenantInfoSaveDto);

    /**
     * 修改租户信息
     *
     * @param tenantInfoUpdateDto 租户信息修改DTO
     * @return boolean
     */
    boolean updateById(TenantInfoUpdateDTO tenantInfoUpdateDto);


    /**
     * 根据id删除租户信息
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

    /**
     * 根据租户id查询租户信息
     *
     * @param tenantId 租户id
     * @return TenantInfoVO
     */
    TenantInfoVO getByTenantId(String tenantId);
}
