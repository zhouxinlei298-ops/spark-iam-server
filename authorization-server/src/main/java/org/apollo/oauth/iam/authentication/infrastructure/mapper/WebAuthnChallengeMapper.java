package org.apollo.oauth.iam.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.apollo.oauth.iam.authentication.infrastructure.entity.WebAuthnChallengeEntity;

/**
 * <p>
 * WebAuthn挑战记录 Mapper，所有生命周期转移都必须是条件原子更新。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：认领语句显式绑定 tenant_id / client_id / interaction_id / purpose，消费与失效语句按服务端生成的不透明 challengeId 定位，租户在认领阶段已校验。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：WebAuthn挑战记录 生命周期只在交互接口层（请求边界绑定一次租户）内流转，
 * 隐式条件与显式谓词同时生效，两者不一致时命中 0 行，fail-closed。新增访问路径必须先在上下文覆盖矩阵中登记绑定入口。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Mapper
public interface WebAuthnChallengeMapper extends BaseMapper<WebAuthnChallengeEntity> {

    /**
     * 原子 claim 一个有效 pending challenge。
     *
     * @param id            challenge ID
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param interactionId 交互 ID
     * @param purpose       用途
     * @param userId        注册或第二因素主体；发现式认证为空
     * @param now           由应用传入的当前时间，避免依赖数据库方言
     * @return 影响行数
     */
    @Update("UPDATE sys_webauthn_challenge SET status = 'VERIFYING', claimed_at = #{now}, "
            + "attempt_count = attempt_count + 1 WHERE id = #{id} AND tenant_id = #{tenantId} "
            + "AND client_id = #{clientId} AND interaction_id = #{interactionId} AND purpose = #{purpose} "
            + "AND ((#{userId} IS NULL AND user_id IS NULL) OR user_id = #{userId}) "
            + "AND status = 'PENDING' AND expires_at > #{now}")
    int claimForVerification(@Param("id") String id,
                             @Param("tenantId") String tenantId,
                             @Param("clientId") String clientId,
                             @Param("interactionId") String interactionId,
                             @Param("purpose") String purpose,
                             @Param("userId") String userId,
                             @Param("now") LocalDateTime now);

    /**
     * 仅将 VERIFYING challenge 标记为 CONSUMED。
     *
     * @param id  challenge ID
     * @param now 由应用传入的消费时间，避免依赖数据库方言
     * @return 影响行数
     */
    @Update("UPDATE sys_webauthn_challenge SET status = 'CONSUMED', consumed_at = #{now} "
            + "WHERE id = #{id} AND status = 'VERIFYING'")
    int completeIfVerifying(@Param("id") String id, @Param("now") LocalDateTime now);

    /**
     * 将当前调用已认领的 challenge 标记为 FAILED。
     *
     * <p>只迁移 VERIFYING，不修改其他交互的 PENDING 挑战，也不覆盖首个终态分类。</p>
     *
     * @param id          challenge ID
     * @param failureCode 失败分类
     * @param now         由应用传入的失败时间，避免依赖数据库方言
     * @return 影响行数
     */
    @Update("UPDATE sys_webauthn_challenge SET status = 'FAILED', failed_at = #{now}, "
            + "failure_code = #{failureCode} WHERE id = #{id} AND status = 'VERIFYING'")
    int failActiveChallenge(@Param("id") String id, @Param("failureCode") String failureCode,
                            @Param("now") LocalDateTime now);

    /**
     * 失效同一交互和用途的 pending challenge。
     *
     * @param tenantId      租户 ID
     * @param clientId      客户端 ID
     * @param interactionId 交互 ID
     * @param purpose       用途
     * @param failureCode   失效分类
     * @param now           由应用传入的失效时间，避免依赖数据库方言
     * @return 影响行数
     */
    @Update("UPDATE sys_webauthn_challenge SET status = 'FAILED', failed_at = #{now}, "
            + "failure_code = #{failureCode} WHERE tenant_id = #{tenantId} AND client_id = #{clientId} "
            + "AND interaction_id = #{interactionId} AND purpose = #{purpose} "
            + "AND status = 'PENDING'")
    int invalidatePending(@Param("tenantId") String tenantId, @Param("clientId") String clientId,
                          @Param("interactionId") String interactionId,
                          @Param("purpose") String purpose, @Param("failureCode") String failureCode,
                          @Param("now") LocalDateTime now);
}
