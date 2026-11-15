package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.VerificationChallengeEntity;

/**
 * <p>
 * 附加验证 Challenge Mapper。
 * </p>
 * <p>
 * 所有状态转换都必须同时命中租户、客户端、交互、验证方法和当前状态，保持原子 claim / complete / fail。
 * 时间列一律由应用侧显式传入，避免依赖数据库方言函数。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：查询与认领显式绑定 tenant_id / client_id / interaction_id / verification_method，消费与失败回退按不透明 challengeId 定位。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：附加验证只在交互接口层（请求边界绑定一次租户）内流转，隐式条件与显式谓词
 * 同时生效——上下文与显式值不一致时命中 0 行，fail-closed；后台清理任务若要访问本表，必须逐租户显式绑定上下文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Mapper
public interface VerificationChallengeMapper extends BaseMapper<VerificationChallengeEntity> {

    /**
     * 查询绑定范围内仍可认领的 Challenge。
     *
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param interactionId 交互 ID
     * @param method        附加验证方法
     * @param now           应用侧当前时间
     * @return 最新待验证 Challenge；不存在时返回 null
     */
    @Select("SELECT * FROM sys_verification_challenge WHERE tenant_id = #{tenantId} "
            + "AND client_id = #{clientId} AND interaction_id = #{interactionId} "
            + "AND verification_method = #{method} AND status = 'PENDING' AND expires_at > #{now} "
            + "ORDER BY created_at DESC LIMIT 1")
    VerificationChallengeEntity findActive(@Param("tenantId") String tenantId,
                                           @Param("clientId") String clientId,
                                           @Param("interactionId") String interactionId,
                                           @Param("method") String method,
                                           @Param("now") LocalDateTime now);

    /**
     * 原子认领待验证 Challenge。
     *
     * @param id            Challenge ID
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param interactionId 交互 ID
     * @param method        附加验证方法
     * @param now           应用侧当前时间
     * @return 影响行数，未命中绑定或已被其他节点认领时为 0
     */
    @Update("UPDATE sys_verification_challenge SET status = 'VERIFYING', attempts = attempts + 1 "
            + "WHERE id = #{id} AND tenant_id = #{tenantId} AND client_id = #{clientId} "
            + "AND interaction_id = #{interactionId} AND verification_method = #{method} "
            + "AND status = 'PENDING' AND expires_at > #{now}")
    int claim(@Param("id") String id, @Param("tenantId") String tenantId,
              @Param("clientId") String clientId, @Param("interactionId") String interactionId,
              @Param("method") String method, @Param("now") LocalDateTime now);

    /**
     * 原子消费已认领的 Challenge。
     *
     * @param id  Challenge ID
     * @param now 应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_verification_challenge SET status = 'CONSUMED', consumed_at = #{now} "
            + "WHERE id = #{id} AND status = 'VERIFYING'")
    int complete(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * 原子记录一次失败；达到尝试上限时锁定，否则回到待验证。
     *
     * @param id          Challenge ID
     * @param maxAttempts 最大尝试次数
     * @return 影响行数
     */
    @Update("UPDATE sys_verification_challenge SET status = "
            + "CASE WHEN attempts >= #{maxAttempts} THEN 'LOCKED' ELSE 'PENDING' END "
            + "WHERE id = #{id} AND status = 'VERIFYING'")
    int failOrLock(@Param("id") String id, @Param("maxAttempts") int maxAttempts);

    /**
     * 失效绑定范围内仍处于待验证或验证中的 Challenge。
     *
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param interactionId 交互 ID
     * @param method        附加验证方法
     * @return 影响行数
     */
    @Update("UPDATE sys_verification_challenge SET status = 'EXPIRED' WHERE tenant_id = #{tenantId} "
            + "AND client_id = #{clientId} AND interaction_id = #{interactionId} "
            + "AND verification_method = #{method} AND status IN ('PENDING', 'VERIFYING')")
    int invalidatePending(@Param("tenantId") String tenantId, @Param("clientId") String clientId,
                          @Param("interactionId") String interactionId, @Param("method") String method);
}
