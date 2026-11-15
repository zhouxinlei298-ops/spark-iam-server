package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantEmailConfigVO;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantEmailConfig;

/**
 * <p>
 * 租户邮件配置 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
public interface TenantEmailConfigService {


    /**
     * 租户邮件配置分页条件查询
     *
     * @param page                  分页入参
     * @param tenantEmailConfigDto 租户邮件配置DTO分页查询对象
     * @return Page<TenantEmailConfigVO>
     */
    Page<TenantEmailConfigVO> page(Page<TenantEmailConfig> page, TenantEmailConfigDTO tenantEmailConfigDto);


    /**
     * 租户邮件配置集合条件查询
     *
     * @param tenantEmailConfigDto 租户邮件配置DTO查询对象
     * @return List<TenantEmailConfigVO>
     */
    List<TenantEmailConfigVO> list(TenantEmailConfigDTO tenantEmailConfigDto);


    /**
     * 根据id查询租户邮件配置
     *
     * @param id id
     * @return TenantEmailConfigVO
     */
    TenantEmailConfigVO getById(Long id);

    /**
     * 新增租户邮件配置
     *
     * @param tenantEmailConfigSaveDto 租户邮件配置新增DTO
     * @return boolean
     */
    boolean save(TenantEmailConfigSaveDTO tenantEmailConfigSaveDto);


    /**
     * 修改租户邮件配置
     *
     * @param tenantEmailConfigUpdateDto 租户邮件配置修改DTO
     * @return boolean
     */
    boolean updateById(TenantEmailConfigUpdateDTO tenantEmailConfigUpdateDto);


    /**
     * 根据id删除租户邮件配置
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
