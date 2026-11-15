package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;

/**
 * <p>
 * 租户信息 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-04-25
 */
public interface TenantInfoRepository extends IService<TenantInfo> {


    /**
     * 根据租户id查询租户信息
     *
     * @param tenantId 租户id
     * @return TenantInfo
     */
    TenantInfo getByTenantId(String tenantId);

    /**
     * 通过目录占位版本 CAS 仲裁同租户上传初始化。
     *
     * @param tenantId 经过认证或管理校验的租户标识
     * @return 取得修改权的租户主键，不存在时为空
     */
    List<String> claimUploadInitialization(String tenantId);

}
