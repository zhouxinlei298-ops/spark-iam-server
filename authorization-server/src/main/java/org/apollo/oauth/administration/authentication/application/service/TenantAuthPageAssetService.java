package org.apollo.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetSaveDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetUpdateDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetVO;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;

/**
 * <p>
 * 租户认证页受控资产 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
public interface TenantAuthPageAssetService {


    /**
     * 租户认证页受控资产分页条件查询
     *
     * @param page                    分页入参
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO分页查询对象
     * @return Page<TenantAuthPageAssetVO>
     */
    Page<TenantAuthPageAssetVO> page(Page<TenantAuthPageAsset> page, TenantAuthPageAssetDTO tenantAuthPageAssetDto);


    /**
     * 租户认证页受控资产集合条件查询
     *
     * @param tenantAuthPageAssetDto: 租户认证页受控资产DTO查询对象
     * @return List<TenantAuthPageAssetVO>
     */
    List<TenantAuthPageAssetVO> list(TenantAuthPageAssetDTO tenantAuthPageAssetDto);


    /**
     * 根据id查询租户认证页受控资产
     *
     * @param id id
     * @return TenantAuthPageAssetVO
     */
    TenantAuthPageAssetVO getById(Long id);

    /**
     * 新增租户认证页受控资产
     *
     * @param tenantAuthPageAssetSaveDto 租户认证页受控资产新增DTO
     * @return boolean
     */
    boolean save(TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto);


    /**
     * 修改租户认证页受控资产
     *
     * @param tenantAuthPageAssetUpdateDto 租户认证页受控资产修改DTO
     * @return boolean
     */
    boolean updateById(TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto);


    /**
     * 根据id删除租户认证页受控资产
     *
     * @param id id
     * @return boolean
     */
    boolean deleteById(Long id);

}
