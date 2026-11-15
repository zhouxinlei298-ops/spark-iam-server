package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;

/**
 * <p>
 * MFA可信设备凭证 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface MfaTrustedDeviceRepository extends IService<MfaTrustedDevice> {


    /**
     * 撤销可信设备凭证（置 revoked_at），仅对未撤销的行生效。
     *
     * @param id 主键ID
     * @return 是否撤销成功（受影响行数 > 0）
     */
    boolean revoke(Long id);

    /**
     * 撤销租户And用户。
     *
     * @param tenantId 租户ID
     * @param userId   用户ID
     * @return 受影响行数
     */
    int revokeByTenantAndUser(String tenantId, Long userId);

    /**
     * 按四元组查询可信设备凭证（不过滤撤销/过期），供 upsert 使用。
     *
     * @param tenantId   租户ID
     * @param userId     用户ID
     * @param appId      应用ID
     * @param deviceHash 设备凭证哈希
     * @return 可信设备，不存在返回 null
     */
    MfaTrustedDevice findByTuple(String tenantId, Long userId, String appId, String deviceHash);
}
