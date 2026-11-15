package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;

/**
 * <p>
 * 租户认证页品牌版本 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-30 17:44:03
 */
public interface TenantAuthPageRevisionRepository extends IService<TenantAuthPageRevision> {

    /**
     * 按显式租户键与版本查询发布快照。
     *
     * @param tenantId 租户 ID
     * @param version  发布版本
     * @return 发布快照
     */
    Optional<TenantAuthPageRevision> findByTenantIdAndVersion(String tenantId, Integer version);

    /**
     * 查询租户发布历史。
     *
     * @param tenantId 租户 ID
     * @return 按版本倒序的发布历史
     */
    List<TenantAuthPageRevision> listByTenantId(String tenantId);

    /**
     * 查询下一个发布版本。
     *
     * @param tenantId 租户 ID
     * @return 当前最大版本加一
     */
    int nextVersion(String tenantId);


}
