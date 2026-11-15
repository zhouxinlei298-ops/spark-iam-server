package com.github.sparkzxl.oauth.iam.authorization.domain.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential;

/**
 * <p>
 * Passkey 凭据仓储端口。
 * </p>
 * <p>
 * 只返回领域对象，不暴露持久化实体；所有写操作必须按租户与用户边界限定，并返回条件更新的结果，
 * 以便调用方在并发竞争时 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface PasskeyCredentialRepository {

    /**
     * 查询用户全部 Passkey 凭据，按最近使用时间倒序。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 凭据列表
     */
    List<PasskeyCredential> findByUser(String tenantId, long userId);

    /**
     * 查询用户 ACTIVE 状态的 Passkey 凭据（051 评审修复：D6 最后因子守卫与步进
     * 可用性只计生效凭据，DISABLED/REVOKED 不再被误计入可达因子）。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return ACTIVE 凭据列表
     */
    List<PasskeyCredential> findActiveByUser(String tenantId, long userId);

    /**
     * 敏感操作步进专用：管理员处于工作租户上下文时，按主体归属租户查询 ACTIVE 凭据（不拼隐式租户条件）。
     *
     * <p>只允许步进链路调用（P5 契约测试限定调用方）；D6 守卫等自服务路径一律使用 {@link #findActiveByUser}。</p>
     *
     * @param tenantId 主体归属租户
     * @param userId   用户 ID
     * @return ACTIVE 凭据列表
     */
    List<PasskeyCredential> findActiveByUserForStepUp(String tenantId, long userId);

    /**
     * 查询当前用户的管理列表，数据库最多返回500条；完整认证数据继续使用findByUser。
     * @param tenantId 可信租户ID
     * @param userId 当前用户ID
     * @return 受限的管理展示列表
     */
    List<PasskeyCredential> findForManagementByUser(String tenantId, long userId);

    /**
     * 按 credentialId 查询用户凭据。
     *
     * @param tenantId     租户 ID
     * @param userId       用户 ID
     * @param credentialId base64url credentialId
     * @return 凭据可选值
     */
    Optional<PasskeyCredential> findByCredentialId(String tenantId, long userId, String credentialId);

    /**
     * 重命名生效中的凭据。
     *
     * @param id         凭据主键
     * @param tenantId   租户 ID
     * @param userId     用户 ID
     * @param deviceName 设备名称
     * @param now        应用侧当前时间
     * @return 条件更新命中时返回 {@code true}
     */
    boolean rename(long id, String tenantId, long userId, String deviceName, Instant now);

    /**
     * 判断租户下是否存在生效中的 Passkey 凭据。
     *
     * <p>用于保护 RP ID：租户已有 {@code ACTIVE} 凭据时禁止修改 {@code rp_id}，避免既有凭据静默失效。</p>
     * <p>隐式租户拦截是追加条件，调用方必须先把请求上下文切到目标租户。</p>
     *
     * @param tenantId 租户 ID
     * @return 存在生效凭据时返回 {@code true}
     */
    boolean existsActiveByTenant(String tenantId);

    /**
     * 按租户与 credentialId 查询凭据状态（不限定状态）。
     *
     * <p>用于断言失败归因：撤销/停用的行仍要能查到，才能区分「未知凭据」与「凭据已失效」。
     * 隐式租户拦截是追加条件，调用方必须先把请求上下文切到目标租户（交互链路已在请求边界绑定）。</p>
     *
     * @param tenantId     租户 ID
     * @param credentialId base64url 凭据 ID
     * @return 凭据状态（ACTIVE/DISABLED/REVOKED）
     */
    java.util.Optional<String> findStatusByCredentialId(String tenantId, String credentialId);
}
