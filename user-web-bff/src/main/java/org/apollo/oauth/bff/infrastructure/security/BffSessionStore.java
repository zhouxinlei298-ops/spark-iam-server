package org.apollo.oauth.bff.infrastructure.security;

import org.apollo.oauth.bff.domain.model.BffLoginContext;

import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2AuthorizationSessionStore;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * BFF会话存储。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
public interface BffSessionStore extends OAuth2AuthorizationSessionStore {

    /**
     * 保存ReturnTo。
     *
     * @param state    state参数
     * @param returnTo returnTo参数
     * @param ttl      TTL参数
     */
    default void saveReturnTo(String state, String returnTo, Duration ttl) {
        saveLoginContext(state, new BffLoginContext(returnTo, null), ttl);
    }

    /**
     * 保存与 state 同寿命的可信登录意图。
     * @param state 授权事务标识
     * @param context 返回路径与原 prompt
     * @param ttl 有效期
     */
    void saveLoginContext(String state, BffLoginContext context, Duration ttl);

    /**
     * 原子消费登录意图，防止恢复时丢失强制登录或 Consent 语义。
     * @param state 已验证的授权事务标识
     * @return 登录意图；缺失时不得猜测原 prompt
     */
    Optional<BffLoginContext> consumeLoginContext(String state);

    /**
     * 消费ReturnTo。
     *
     * @param state state参数
     * @return 查询结果，可能为空
     */
    default Optional<String> consumeReturnTo(String state) {
        return consumeLoginContext(state).map(BffLoginContext::returnTo);
    }

    /**
     * 记录该 state 事务已进入"自动重启链"（预算已用一次）。
     *
     * <p>预算随新 attempt 延续：重启时为新 state 写入该标记，新 attempt 再次失效时不再重启，
     * 从而保证 BFF 链路最多自动重启一次、不进入循环（计划 §11.3、ADR-0004 D4）。</p>
     *
     * @param state state参数
     * @param ttl   TTL参数
     */
    void saveRecoveryAttempt(String state, Duration ttl);

    /**
     * 查询该 state 事务是否已用过自动重启预算。
     *
     * @param state state参数
     * @return 已用过返回 true
     */
    boolean isRecoveryAttempt(String state);

    /**
     * 保存会话。
     *
     * @param session 会话参数
     */
    void saveSession(BffSession session);

    /**
     * 原子更新仍存在的会话，禁止恢复已删除会话。
     *
     * @param session 已存在会话的新状态
     * @return 更新成功时返回 true，会话缺失或失效时返回 false
     */
    boolean updateSession(BffSession session);

    /**
     * 查询会话。
     *
     * @param sessionId 会话ID
     * @return 查询结果，可能为空
     */
    Optional<BffSession> findSession(String sessionId);

    /**
     * 经主体二级索引列出一个认证主体的全部活跃会话
     *
     * <p>已过期会话会被剔除（索引条目同步清理），调用方可把结果视作该主体当前会话全集。
     * 实现必须把范围严格限定在给定主体之内——这是会话管理的所有权边界。</p>
     *
     * @param subject 认证主体标识
     * @return 该主体的活跃会话列表；主体为空或名下无会话时返回空列表
     */
    List<BffSession> findSessionsBySubject(String subject);

    /**
     * 移除会话。
     *
     * @param sessionId 会话ID
     */
    void removeSession(String sessionId);

    /**
     * 转换为uch会话。
     *
     * @param sessionId    会话ID
     * @param newExpiresAt new过期时间参数
     * @return 是否成功
     */
    boolean touchSession(String sessionId, Instant newExpiresAt);

    /**
     * tryAcquire刷新锁。
     *
     * @param sessionId 会话ID
     * @param lockValue 锁值参数
     * @param ttl       TTL参数
     * @return 是否成功
     */
    boolean tryAcquireRefreshLock(String sessionId, String lockValue, Duration ttl);

    /**
     * release刷新锁。
     *
     * @param sessionId 会话ID
     * @param lockValue 锁值参数
     */
    void releaseRefreshLock(String sessionId, String lockValue);
}
