package org.apollo.oauth.administration.authentication.application.convert;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetSaveDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetUpdateDTO;
import org.apollo.oauth.administration.authentication.application.model.TenantAuthPageAssetVO;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantAuthPageAsset;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * <p>
 * 租户认证页受控资产 转换类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 19:47:47
 */
@Mapper
public interface TenantAuthPageAssetConvert {

    TenantAuthPageAssetConvert INSTANCE = Mappers.getMapper(TenantAuthPageAssetConvert.class);

    /**
     * tenantAuthPageAssetDto转换为TenantAuthPageAsset
     *
     * @param tenantAuthPageAssetDto 租户认证页受控资产DTO对象
     * @return TenantAuthPageAsset
     */
    TenantAuthPageAsset convertTenantAuthPageAsset(TenantAuthPageAssetDTO tenantAuthPageAssetDto);

    /**
     * tenantAuthPageAssetSaveDto转换为TenantAuthPageAsset
     *
     * @param tenantAuthPageAssetSaveDto 租户认证页受控资产保存对象
     * @return TenantAuthPageAsset
     */
    TenantAuthPageAsset convertTenantAuthPageAsset(TenantAuthPageAssetSaveDTO tenantAuthPageAssetSaveDto);

    /**
     * tenantAuthPageAssetUpdateDto转换为TenantAuthPageAsset
     *
     * @param tenantAuthPageAssetUpdateDto 租户认证页受控资产更新对象
     * @return TenantAuthPageAsset
     */
    TenantAuthPageAsset convertTenantAuthPageAsset(TenantAuthPageAssetUpdateDTO tenantAuthPageAssetUpdateDto);

    /**
     * TenantAuthPageAsset转换为TenantAuthPageAssetVO
     *
     * @param tenantAuthPageAsset 租户认证页受控资产DTO对象
     * @return TenantAuthPageAssetVO
     */
    TenantAuthPageAssetVO convertTenantAuthPageAssetVo(TenantAuthPageAsset tenantAuthPageAsset);

    /**
     * tenantAuthPageAsset列表转换为TenantAuthPageAssetVO列表
     *
     * @param tenantAuthPageAssetList 租户认证页受控资产列表
     * @return List<TenantAuthPageAssetVO>
     */
    List<TenantAuthPageAssetVO> convertTenantAuthPageAssetVoList(List<TenantAuthPageAsset> tenantAuthPageAssetList);

    /**
     * 租户认证页受控资产分页对象转换为TenantAuthPageAssetVO分页对象
     *
     * @param tenantAuthPageAssetPage 租户认证页受控资产分页对象
     * @return Page<TenantAuthPageAssetVO>
     */
    Page<TenantAuthPageAssetVO> convertTenantAuthPageAssetVoPage(Page<TenantAuthPageAsset> tenantAuthPageAssetPage);
}
