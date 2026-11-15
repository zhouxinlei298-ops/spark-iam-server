package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.UserVerificationCredentialEntity;

/**
 * <p>
 * 用户附加验证凭据 Mapper。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：查询 / 覆盖 / 停用显式绑定 tenant_id 与 user_id，激活与成功/失败计数按已按租户读取的凭据主键更新。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：登录交互、个人自服务与敏感操作守卫入口都在请求边界绑定一次租户，
 * 隐式条件与显式谓词同时生效，不一致时命中 0 行，fail-closed。
 * </p>
 * <p>
 * 例外（051 敏感操作步进专用，{@code ForStepUp} 后缀）：管理员切换工作租户后，请求上下文是工作租户，
 * 而凭据属于主体归属租户。仅步进链路使用的方法声明方法级 {@code @InterceptorIgnore(tenantLine = "true")}，
 * 只由显式 {@code tenant_id} 谓词（来自已认证身份的归属租户）限定；共享路径一律保留隐式租户双保险
 * （P5 契约测试登记并限定其调用方）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Mapper
public interface UserVerificationCredentialMapper extends BaseMapper<UserVerificationCredentialEntity> {

    /**
     * 查询用户激活凭据。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param method   附加验证方法
     * @return 凭据实体
     */
    @Select("SELECT * FROM sys_user_verification_credential WHERE tenant_id = #{tenantId} "
            + "AND user_id = #{userId} AND verification_method = #{method} AND status = 'ACTIVE' LIMIT 1")
    UserVerificationCredentialEntity findActive(@Param("tenantId") String tenantId,
                                                @Param("userId") Long userId,
                                                @Param("method") String method);

    /**
     * 步进专用查询：管理员处于工作租户上下文时按主体归属租户读取激活凭据。
     *
     * @param tenantId 租户 ID（主体归属租户）
     * @param userId   用户 ID
     * @param method   附加验证方法
     * @return 凭据实体
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_user_verification_credential WHERE tenant_id = #{tenantId} "
            + "AND user_id = #{userId} AND verification_method = #{method} AND status = 'ACTIVE' LIMIT 1")
    UserVerificationCredentialEntity findActiveForStepUp(@Param("tenantId") String tenantId,
                                                         @Param("userId") Long userId,
                                                         @Param("method") String method);

    /**
     * 记录成功并清零连续失败计数。
     *
     * @param tenantId 租户 ID（凭据所属租户）
     * @param id       凭据 ID
     * @param now      应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_user_verification_credential SET failure_count = 0, locked_until = NULL, "
            + "last_used_at = #{now}, verified_at = #{now}, "
            + "updated_at = #{now} WHERE id = #{id} AND tenant_id = #{tenantId} AND status = 'ACTIVE'")
    int recordSuccess(@Param("tenantId") String tenantId, @Param("id") Long id,
                      @Param("now") LocalDateTime now);

    /**
     * 步进专用成功回写：工作租户上下文中按凭据自身租户回写。
     *
     * @param tenantId 租户 ID（凭据所属租户）
     * @param id       凭据 ID
     * @param now      应用侧当前时间
     * @return 影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_user_verification_credential SET failure_count = 0, locked_until = NULL, "
            + "last_used_at = #{now}, verified_at = #{now}, "
            + "updated_at = #{now} WHERE id = #{id} AND tenant_id = #{tenantId} AND status = 'ACTIVE'")
    int recordSuccessForStepUp(@Param("tenantId") String tenantId, @Param("id") Long id,
                               @Param("now") LocalDateTime now);

    /**
     * 记录失败；连续第五次失败时锁定凭据。
     *
     * @param tenantId 租户 ID（凭据所属租户）
     * @param id       凭据 ID
     * @param now      应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_user_verification_credential SET failure_count = failure_count + 1, "
            + "updated_at = #{now} WHERE id = #{id} AND tenant_id = #{tenantId} AND status = 'ACTIVE'")
    int recordFailure(@Param("tenantId") String tenantId, @Param("id") Long id,
                      @Param("now") LocalDateTime now);

    /**
     * 步进专用失败计数：工作租户上下文中按凭据自身租户计数（跨租户步进失败不得静默漏计）。
     *
     * @param tenantId 租户 ID（凭据所属租户）
     * @param id       凭据 ID
     * @param now      应用侧当前时间
     * @return 影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_user_verification_credential SET failure_count = failure_count + 1, "
            + "updated_at = #{now} WHERE id = #{id} AND tenant_id = #{tenantId} AND status = 'ACTIVE'")
    int recordFailureForStepUp(@Param("tenantId") String tenantId, @Param("id") Long id,
                               @Param("now") LocalDateTime now);

    /**
     * 查询指定实例的凭据，包含尚未确认的绑定。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param method     附加验证方法
     * @param instanceId 实例标识
     * @return 凭据实体；不存在时返回 null
     */
    @Select("SELECT * FROM sys_user_verification_credential WHERE tenant_id = #{tenantId} "
            + "AND user_id = #{userId} AND verification_method = #{method} AND instance_id = #{instanceId} LIMIT 1")
    UserVerificationCredentialEntity findInstance(@Param("tenantId") String tenantId,
                                                  @Param("userId") Long userId,
                                                  @Param("method") String method,
                                                  @Param("instanceId") String instanceId);

    /**
     * 覆盖非生效实例的绑定材料，保留唯一实例约束。
     *
     * <p>除了未确认绑定外，还必须覆盖“解绑后保留的 DISABLED 行”。这类行的 {@code verified_at}
     * 仍保留历史确认时间；若只匹配待确认行，重新绑定会误判为无行并插入，命中用户级唯一键。</p>
     *
     * @param tenantId         租户 ID
     * @param userId           用户 ID
     * @param method           附加验证方法
     * @param instanceId       实例标识
     * @param secretCiphertext 新的 secret 密文
     * @param displayName      显示名称
     * @param now              应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_user_verification_credential SET secret_ciphertext = #{secretCiphertext}, "
            + "display_name = #{displayName}, status = 'DISABLED', verified_at = NULL, "
            + "failure_count = 0, locked_until = NULL, last_used_at = NULL, updated_at = #{now} "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND verification_method = #{method} "
            + "AND instance_id = #{instanceId} AND status <> 'ACTIVE'")
    int resetPendingEnrollment(@Param("tenantId") String tenantId, @Param("userId") Long userId,
                               @Param("method") String method, @Param("instanceId") String instanceId,
                               @Param("secretCiphertext") String secretCiphertext,
                               @Param("displayName") String displayName, @Param("now") LocalDateTime now);

    /**
     * 原子确认尚未验证的绑定。
     *
     * @param id  凭据 ID
     * @param now 应用侧当前时间
     * @return 影响行数，未命中未确认状态时为 0
     */
    @Update("UPDATE sys_user_verification_credential SET status = 'ACTIVE', verified_at = #{now}, "
            + "failure_count = 0, locked_until = NULL, updated_at = #{now} "
            + "WHERE id = #{id} AND status = 'DISABLED' AND verified_at IS NULL")
    int activatePending(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 停用指定实例的凭据。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param method     附加验证方法
     * @param instanceId 实例标识
     * @param now        应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_user_verification_credential SET status = 'DISABLED', updated_at = #{now} "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND verification_method = #{method} "
            + "AND instance_id = #{instanceId} AND status = 'ACTIVE'")
    int disable(@Param("tenantId") String tenantId, @Param("userId") Long userId,
                @Param("method") String method, @Param("instanceId") String instanceId,
                @Param("now") LocalDateTime now);

    /**
     * 覆盖尚未确认的投递目标绑定材料；已生效的绑定会先回到未确认状态。
     *
     * @param tenantId         租户 ID
     * @param userId           用户 ID
     * @param method           附加验证方法
     * @param instanceId       实例标识
     * @param targetCiphertext 新的投递目标密文
     * @param targetMasked     脱敏投递目标
     * @param displayName      显示名称
     * @param now              应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_user_verification_credential SET target_ciphertext = #{targetCiphertext}, "
            + "target_masked = #{targetMasked}, display_name = #{displayName}, status = 'DISABLED', "
            + "verified_at = NULL, failure_count = 0, locked_until = NULL, updated_at = #{now} "
            + "WHERE tenant_id = #{tenantId} AND user_id = #{userId} AND verification_method = #{method} "
            + "AND instance_id = #{instanceId}")
    int resetPendingTargetEnrollment(@Param("tenantId") String tenantId, @Param("userId") Long userId,
                                     @Param("method") String method, @Param("instanceId") String instanceId,
                                     @Param("targetCiphertext") String targetCiphertext,
                                     @Param("targetMasked") String targetMasked,
                                     @Param("displayName") String displayName,
                                     @Param("now") LocalDateTime now);
}
