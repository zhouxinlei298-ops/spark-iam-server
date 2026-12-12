package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;

/**
 * <p>
 * IAM 签名密钥 Mapper 接口。
 * </p>
 *
 * <p>sys_iam_sign_key 表无 tenant_id 列，属于 issuer 维度的协议运行面：启动期引导与
 * provider 加载均无请求租户上下文，管理面也按 issuer 全局维度操作，因此整个 Mapper
 * 声明租户拦截豁免（可信查找键为 issuer/key_id 等显式谓词）。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-15 17:11:38
 */
@Mapper
@InterceptorIgnore(tenantLine = "true")
public interface IamSignKeyMapper extends BaseMapper<IamSignKey> {

    /**
     * 退役当前激活。
     *
     * @param issuer     issuer参数
     * @param algorithm  algorithm参数
     * @param excludedId excludedID
     * @param changedAt  changed时间参数
     * @return 受影响行数
     */
    @Update("UPDATE sys_iam_sign_key SET state = 'RETIRED', active_key_marker = NULL, "
            + "state_version = state_version + 1, retired_at = #{changedAt}, updated_at = #{changedAt} "
            + "WHERE issuer = #{issuer} AND algorithm = #{algorithm} AND id <> #{excludedId} "
            + "AND state = 'ACTIVE' AND active_key_marker = 'ACTIVE'")
    int retireCurrentActive(@Param("issuer") String issuer,
                            @Param("algorithm") String algorithm,
                            @Param("excludedId") Long excludedId,
                            @Param("changedAt") LocalDateTime changedAt);

    /**
     * 状态转换。
     *
     * @param id              主键ID
     * @param expectedState   expectedState参数
     * @param expectedVersion expected版本参数
     * @param nextState       nextState参数
     * @param activeMarker    激活Marker参数
     * @param activatedAt     activated时间参数
     * @param retiredAt       retired时间参数
     * @param revokedAt       revoked时间参数
     * @param changedAt       changed时间参数
     * @return 受影响行数
     */
    @Update("UPDATE sys_iam_sign_key SET state = #{nextState}, active_key_marker = #{activeMarker}, "
            + "state_version = state_version + 1, "
            + "activated_at = CASE WHEN #{activatedAt} IS NULL THEN activated_at ELSE #{activatedAt} END, "
            + "retired_at = CASE WHEN #{retiredAt} IS NULL THEN retired_at ELSE #{retiredAt} END, "
            + "revoked_at = CASE WHEN #{revokedAt} IS NULL THEN revoked_at ELSE #{revokedAt} END, "
            + "updated_at = #{changedAt} "
            + "WHERE id = #{id} AND state = #{expectedState} AND state_version = #{expectedVersion}")
    int transition(@Param("id") Long id,
                   @Param("expectedState") String expectedState,
                   @Param("expectedVersion") Integer expectedVersion,
                   @Param("nextState") String nextState,
                   @Param("activeMarker") String activeMarker,
                   @Param("activatedAt") LocalDateTime activatedAt,
                   @Param("retiredAt") LocalDateTime retiredAt,
                   @Param("revokedAt") LocalDateTime revokedAt,
                   @Param("changedAt") LocalDateTime changedAt);

}