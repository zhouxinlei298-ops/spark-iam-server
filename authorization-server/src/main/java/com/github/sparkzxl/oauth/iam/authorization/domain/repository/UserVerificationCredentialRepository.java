package com.github.sparkzxl.oauth.iam.authorization.domain.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;

/**
 * <p>
 * 用户附加验证凭据仓储端口。
 * </p>
 * <p>
 * 只返回领域对象。待确认绑定的写入以“同一实例唯一”为约束：已有行按语义覆盖，无行则新建；
 * 激活、记录失败、记录成功与停用都是条件更新，未命中时必须返回 {@code false}。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface UserVerificationCredentialRepository {

    /**
     * 查询用户全部附加验证凭据。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 按验证方法排序的凭据列表
     */
    List<VerificationCredential> findByUser(String tenantId, long userId);

    /**
     * 查询当前用户的管理列表，数据库最多返回500条；完整认证数据继续使用findByUser。
     * @param tenantId 可信租户ID
     * @param userId 当前用户ID
     * @return 受限的管理展示列表
     */
    List<VerificationCredential> findForManagementByUser(String tenantId, long userId);

    /**
     * 查询用户已生效的附加验证凭据。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param method   附加验证方法
     * @return 凭据可选值
     */
    Optional<VerificationCredential> findActive(String tenantId, long userId, String method);

    /**
     * 敏感操作步进专用：管理员处于工作租户上下文时，按主体归属租户查询已生效凭据（不拼隐式租户条件）。
     *
     * <p>只允许步进链路调用（P5 契约测试限定调用方）；登录与自服务路径一律使用 {@link #findActive}。</p>
     *
     * @param tenantId 主体归属租户
     * @param userId   用户 ID
     * @param method   附加验证方法
     * @return 凭据可选值
     */
    Optional<VerificationCredential> findActiveForStepUp(String tenantId, long userId, String method);

    /**
     * 查询指定实例的凭据，包含尚未确认的绑定。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param method     附加验证方法
     * @param instanceId 实例标识
     * @return 凭据可选值
     */
    Optional<VerificationCredential> findInstance(String tenantId, long userId, String method, String instanceId);

    /**
     * 保存待确认的密钥绑定（TOTP）。
     *
     * <p>已存在未确认行时覆盖密钥材料；不存在时新建未确认行。已生效的绑定必须由调用方先拒绝。</p>
     *
     * @param tenantId         租户 ID
     * @param userId           用户 ID
     * @param method           附加验证方法
     * @param instanceId       实例标识
     * @param secretCiphertext 密钥密文
     * @param displayName      展示名称
     * @param now              应用侧当前时间
     */
    void savePendingSecret(String tenantId, long userId, String method, String instanceId, String secretCiphertext,
                           String displayName, Instant now);

    /**
     * 保存待确认的投递目标绑定（SMS）。
     *
     * <p>已存在行时覆盖投递目标并回到未确认状态，使原目标立即失效；不存在时新建未确认行。</p>
     *
     * @param tenantId         租户 ID
     * @param userId           用户 ID
     * @param method           附加验证方法
     * @param instanceId       实例标识
     * @param targetCiphertext 投递目标密文
     * @param targetMasked     脱敏投递目标
     * @param displayName      展示名称
     * @param now              应用侧当前时间
     */
    void savePendingTarget(String tenantId, long userId, String method, String instanceId, String targetCiphertext,
                           String targetMasked, String displayName, Instant now);

    /**
     * 原子确认尚未验证的绑定。
     *
     * @param id  凭据主键
     * @param now 应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean activatePending(long id, Instant now);

    /**
     * 记录一次连续失败。
     *
     * @param tenantId 凭据所属租户（取自按租户读出的凭据，不取请求上下文）
     * @param id       凭据主键
     * @param now      应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean recordFailure(String tenantId, long id, Instant now);

    /**
     * 记录一次成功并清零连续失败计数。
     *
     * @param tenantId 凭据所属租户（取自按租户读出的凭据，不取请求上下文）
     * @param id       凭据主键
     * @param now      应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean recordSuccess(String tenantId, long id, Instant now);

    /**
     * 敏感操作步进专用：按凭据自身租户记录一次连续失败（不拼隐式租户条件）。
     *
     * @param tenantId 凭据所属租户
     * @param id       凭据主键
     * @param now      应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean recordFailureForStepUp(String tenantId, long id, Instant now);

    /**
     * 敏感操作步进专用：按凭据自身租户记录一次成功并清零连续失败计数（不拼隐式租户条件）。
     *
     * @param tenantId 凭据所属租户
     * @param id       凭据主键
     * @param now      应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean recordSuccessForStepUp(String tenantId, long id, Instant now);

    /**
     * 停用指定实例的生效凭据。
     *
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param method     附加验证方法
     * @param instanceId 实例标识
     * @param now        应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean disable(String tenantId, long userId, String method, String instanceId, Instant now);
}
