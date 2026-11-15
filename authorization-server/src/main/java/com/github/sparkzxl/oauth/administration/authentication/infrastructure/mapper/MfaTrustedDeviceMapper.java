package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.MfaTrustedDevice;

/**
 * <p>
 * MFA可信设备凭证 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface MfaTrustedDeviceMapper extends BaseMapper<MfaTrustedDevice> {

    /**
     * 撤销可信设备凭证：置 revoked_at = NOW()，仅对未撤销的行生效。
     *
     * @param id 主键ID
     * @return 受影响行数
     */
    @Update("UPDATE sys_mfa_trusted_device SET revoked_at = NOW(), updated_at = NOW() "
            + "WHERE id = #{id} AND revoked_at IS NULL")
    @InterceptorIgnore(tenantLine = "true")
    int revoke(@Param("id") Long id);

    /**
     * 撤销租户And用户。
     *
     * @param tenantId 租户ID
     * @param userId   用户ID
     * @return 受影响行数
     */
    @Update("UPDATE sys_mfa_trusted_device SET revoked_at = NOW(), updated_at = NOW() "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND revoked_at IS NULL")
    @InterceptorIgnore(tenantLine = "true")
    int revokeByTenantAndUser(@Param("tenantId") String tenantId, @Param("userId") Long userId);

    /**
     * 按四元组查询可信设备凭证（不过滤撤销/过期），供 upsert 使用。
     *
     * @param tenantId   租户ID
     * @param userId     用户ID
     * @param appId      应用ID
     * @param deviceHash 设备凭证哈希
     * @return 可信设备，不存在返回 null
     */
    @Select("SELECT * FROM sys_mfa_trusted_device "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} "
            + "AND app_id = #{appId} AND device_hash = #{deviceHash} LIMIT 1")
    @InterceptorIgnore(tenantLine = "true")
    MfaTrustedDevice findByTuple(@Param("tenantId") String tenantId,
                                 @Param("userId") Long userId,
                                 @Param("appId") String appId,
                                 @Param("deviceHash") String deviceHash);
}
