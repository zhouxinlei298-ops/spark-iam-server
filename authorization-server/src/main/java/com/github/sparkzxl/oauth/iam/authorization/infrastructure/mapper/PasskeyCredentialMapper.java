package com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;

/**
 * <p>
 * Passkey 凭据 Mapper。
 * </p>
 * <p>
 * 该表属于 0020 认证切换表：认证状态更新按租户与 credentialId 显式限定，credentialId 查询由适配器再次校验记录租户。
 * 本表已纳入 MyBatis-Plus 隐式租户拦截：上下文绑定收敛后，Passkey 管理（{@code /admin/**}）与 Passkey 登录 / 附加验证
 * （{@code /oauth/interactions/**}）都在请求边界绑定一次租户，因此隐式条件与下方显式 {@code tenant_id = #{tenantId}}
 * 形成双保险——两者不一致时命中 0 行，fail-closed。
 * </p>
 * <p>
 * 例外（051 敏感操作步进专用，{@code ForStepUp} 后缀）：管理员切换工作租户后，请求上下文是工作租户，而 Passkey
 * 属于主体归属租户。仅步进仪式使用的方法声明方法级 {@code @InterceptorIgnore(tenantLine = "true")}：
 * {@code selectActiveByUserForStepUp} 与 {@code updateAuthenticationStateForStepUp} 由显式 {@code tenant_id} 限定；
 * {@code selectByCredentialIdForStepUp} 依赖全局唯一索引 {@code uk_passkey_credential_id}，并由 WebAuthn 框架
 * 按租户、状态与 userHandle 回校。共享路径一律保留隐式租户双保险（P5 契约测试登记并限定其调用方）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Mapper
public interface PasskeyCredentialMapper extends BaseMapper<PasskeyCredentialEntity> {

    /**
     * 步进专用：查询主体在归属租户下生效中的凭据（最近使用在前），供 allowCredentials 与可达性判定。
     *
     * @param tenantId 租户 ID（主体归属租户）
     * @param userId   用户 ID
     * @return 生效凭据列表
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_passkey_credential WHERE tenant_id = #{tenantId} AND user_id = #{userId} "
            + "AND status = 'ACTIVE' ORDER BY last_used_at DESC")
    List<PasskeyCredentialEntity> selectActiveByUserForStepUp(@Param("tenantId") String tenantId,
                                                              @Param("userId") long userId);

    /**
     * 步进专用：按全局唯一的 credentialId 查询凭据（不限定状态，由 WebAuthn 框架按租户/状态回校）。
     *
     * @param credentialId base64url 凭据 ID
     * @return 凭据实体；不存在时返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_passkey_credential WHERE credential_id = #{credentialId} LIMIT 1")
    PasskeyCredentialEntity selectByCredentialIdForStepUp(@Param("credentialId") String credentialId);

    /**
     * 步进专用：按归属租户与 userHandle 查询最早创建的生效凭据（发现式解析，显式租户限定）。
     *
     * @param tenantId   租户 ID（主体归属租户）
     * @param userHandle base64url user handle
     * @return 凭据实体；不存在时返回 {@code null}
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM sys_passkey_credential WHERE tenant_id = #{tenantId} "
            + "AND user_handle = #{userHandle} AND status = 'ACTIVE' ORDER BY id ASC LIMIT 1")
    PasskeyCredentialEntity selectFirstActiveByUserHandleForStepUp(@Param("tenantId") String tenantId,
                                                                  @Param("userHandle") String userHandle);

    /**
     * 步进专用：在工作租户上下文中按凭据归属租户更新认证状态。
     *
     * @param tenantId     租户 ID
     * @param credentialId 凭据 ID
     * @param signCount    最新签名计数
     * @param backupState  最新备份状态
     * @param now          应用侧当前时间
     * @return 影响行数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE sys_passkey_credential SET sign_count = #{signCount}, backup_state = #{backupState}, "
            + "last_used_at = #{now}, updated_at = #{now}, "
            + "version = version + 1 WHERE tenant_id = #{tenantId} AND credential_id = #{credentialId} "
            + "AND status = 'ACTIVE' AND (sign_count = 0 OR sign_count < #{signCount})")
    int updateAuthenticationStateForStepUp(@Param("tenantId") String tenantId,
                                           @Param("credentialId") String credentialId,
                                           @Param("signCount") long signCount,
                                           @Param("backupState") boolean backupState,
                                           @Param("now") LocalDateTime now);

    /**
     * 仅在租户、凭据和 ACTIVE 状态全部匹配时更新认证状态，保留历史风险字段。
     *
     * @param tenantId     租户 ID
     * @param credentialId 凭据 ID
     * @param signCount    最新签名计数
     * @param backupState  最新备份状态
     * @param now          应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_passkey_credential SET sign_count = #{signCount}, backup_state = #{backupState}, "
            + "last_used_at = #{now}, updated_at = #{now}, "
            + "version = version + 1 WHERE tenant_id = #{tenantId} AND credential_id = #{credentialId} "
            + "AND status = 'ACTIVE' AND (sign_count = 0 OR sign_count < #{signCount})")
    int updateAuthenticationState(@Param("tenantId") String tenantId,
                                  @Param("credentialId") String credentialId,
                                  @Param("signCount") long signCount,
                                  @Param("backupState") boolean backupState,
                                  @Param("now") LocalDateTime now);

    /**
     * 更新设备名称。
     *
     * @param id         主键ID
     * @param tenantId   租户ID
     * @param userId     用户ID
     * @param deviceName 设备名称参数
     * @param now        now参数
     * @return 受影响行数
     */
    @Update("UPDATE sys_passkey_credential SET device_name = #{deviceName}, updated_at = #{now}, "
            + "version = version + 1 WHERE id = #{id} AND tenant_id = #{tenantId} AND user_id = #{userId} "
            + "AND status = 'ACTIVE'")
    int updateDeviceName(@Param("id") long id, @Param("tenantId") String tenantId,
                         @Param("userId") long userId, @Param("deviceName") String deviceName,
                         @Param("now") LocalDateTime now);

    /**
     * 按完整归属和期望旧状态执行凭据生命周期原子迁移。
     *
     * @param tenantId       租户 ID
     * @param userId         用户 ID
     * @param credentialId   base64url credential ID
     * @param rpId           RP ID
     * @param expectedStatus 期望旧状态
     * @param targetStatus   目标状态
     * @param now            应用侧当前时间
     * @return 影响行数
     */
    @Update("UPDATE sys_passkey_credential SET status = #{targetStatus}, updated_at = #{now}, "
            + "version = version + 1 WHERE tenant_id = #{tenantId} AND user_id = #{userId} "
            + "AND credential_id = #{credentialId} AND rp_id = #{rpId} "
            + "AND status = #{expectedStatus}")
    int transitionStatus(@Param("tenantId") String tenantId,
                         @Param("userId") long userId,
                         @Param("credentialId") String credentialId,
                         @Param("rpId") String rpId,
                         @Param("expectedStatus") String expectedStatus,
                         @Param("targetStatus") String targetStatus,
                         @Param("now") LocalDateTime now);

    /**
     * 按完整归属查询任意状态凭据，供生命周期服务区分归属错误和状态错误。
     *
     * @param tenantId     租户 ID
     * @param userId       用户 ID
     * @param credentialId base64url credential ID
     * @return 凭据实体；不存在时返回 {@code null}
     */
    @Select("SELECT id, tenant_id, user_id, user_handle, credential_id, public_key, sign_count, "
            + "backup_eligible, backup_state, uv_initialized, rp_id, status, aaguid, attestation_type, "
            + "attestation_format, transports, clone_warning, clone_warning_at "
            + "FROM sys_passkey_credential WHERE tenant_id = #{tenantId} AND user_id = #{userId} "
            + "AND credential_id = #{credentialId} LIMIT 1")
    PasskeyCredentialEntity selectOwnedByCredentialId(@Param("tenantId") String tenantId,
                                                      @Param("userId") long userId,
                                                      @Param("credentialId") String credentialId);

    /**
     * 统计租户下生效中的凭据数量。
     *
     * <p>隐式租户拦截是追加条件：调用方必须先把请求上下文切到目标租户（平台管理员维护其他租户的
     * RP 配置时由应用服务显式切换），显式谓词与隐式条件不一致时命中 0 行，保持 fail-closed。</p>
     *
     * @param tenantId 租户 ID
     * @return 生效凭据数量
     */
    @Select("SELECT COUNT(1) FROM sys_passkey_credential WHERE tenant_id = #{tenantId} AND status = 'ACTIVE'")
    long countActiveByTenantId(@Param("tenantId") String tenantId);

    /**
     * 按租户与 credentialId 查询凭据状态（不限定状态）。
     *
     * <p>断言失败时用于归因：撤销/停用的凭据仍能查到，从而区分「未知凭据」与「凭据已失效」。
     * 不声明 {@code @InterceptorIgnore}：隐式租户条件与显式 {@code tenant_id} 形成双保险。</p>
     *
     * @param tenantId     租户 ID
     * @param credentialId base64url 凭据 ID
     * @return 凭据状态；不存在时返回 {@code null}
     */
    @Select("SELECT status FROM sys_passkey_credential WHERE tenant_id = #{tenantId} "
            + "AND credential_id = #{credentialId} LIMIT 1")
    String selectStatusByCredentialId(@Param("tenantId") String tenantId,
                                      @Param("credentialId") String credentialId);
}
