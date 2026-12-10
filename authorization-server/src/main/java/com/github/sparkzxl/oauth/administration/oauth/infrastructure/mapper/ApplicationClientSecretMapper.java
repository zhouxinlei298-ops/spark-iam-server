package com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;

/**
 * <p>
 * 应用客户端密钥轮换配置 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ApplicationClientSecretMapper extends BaseMapper<ApplicationClientSecret> {

    /**
     * 查询Usable应用ID协议列表。
     *
     * @param appId 应用ID
     * @param now   now参数
     * @return 结果列表，无匹配记录时为空
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT id, tenant_id, app_id, secret_hash, secret_hint, status, expires_at, issued_at "
            + "FROM sys_application_client_secret WHERE app_id = #{appId} "
            + "AND status IN ('ACTIVE', 'RETIRING') AND (expires_at IS NULL OR expires_at > #{now})")
    List<ApplicationClientSecret> listUsableByAppIdForProtocol(@Param("appId") String appId,
                                                               @Param("now") LocalDateTime now);

    /**
     * 轮换时将 ACTIVE 行置为 RETIRING 并写入宽限到期时间（051 M3：修复"旧密钥永生"）。
     *
     * <p>expires_at 取 max(原值, 宽限截止)：原值为 NULL（永生缺陷行）必填宽限截止。
     * CASE WHEN 写法为 MySQL / PostgreSQL / KingbaseES / H2 通用，不依赖方言函数。</p>
     *
     * @param appId         应用ID
     * @param graceDeadline 宽限截止时间（now+24h）
     * @return 受影响行数
     */
    @Update("UPDATE sys_application_client_secret SET status = 'RETIRING', expires_at = "
            + "CASE WHEN expires_at IS NULL THEN #{graceDeadline} "
            + "WHEN expires_at > #{graceDeadline} THEN expires_at "
            + "ELSE #{graceDeadline} END "
            + "WHERE app_id = #{appId} AND status = 'ACTIVE'")
    int retireActiveWithGracePeriod(@Param("appId") String appId,
                                    @Param("graceDeadline") LocalDateTime graceDeadline);

    /**
     * 轮换回滚（ADR-0018）：把仍在宽限期内的 RETIRING 行恢复为 ACTIVE。
     *
     * <p>到期时间保持退役时写入的宽限截止；条件含状态与宽限，并发下已被吊销或宽限已过的行不会被复活。</p>
     *
     * @param id  密钥主键
     * @param now 当前时间
     * @return 受影响行数
     */
    @Update("UPDATE sys_application_client_secret SET status = 'ACTIVE' "
            + "WHERE id = #{id} AND status = 'RETIRING' AND expires_at > #{now}")
    int restoreRetiring(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 宽限期到期的整理（ADR-0018 状态机闭合）：把已过宽限截止的 RETIRING 行置为 REVOKED。
     *
     * <p>这是整理而非安全兜底：认证侧 {@link #listUsableByAppIdForProtocol} 已按到期时间过滤，到期行本就不可用。
     * 条件同时含状态与到期时间，与并发吊销（RETIRING → REVOKED）及回滚（只恢复宽限内的行）互斥——
     * 任一方先完成时另一方影响 0 行；{@code expires_at} 为空的行不在此处理。</p>
     *
     * @param appId 应用ID
     * @param now   当前时间
     * @return 受影响行数
     */
    @Update("UPDATE sys_application_client_secret SET status = 'REVOKED' "
            + "WHERE app_id = #{appId} AND status = 'RETIRING' AND expires_at <= #{now}")
    int revokeExpiredRetiring(@Param("appId") String appId, @Param("now") LocalDateTime now);
}
