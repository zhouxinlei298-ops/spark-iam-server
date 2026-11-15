package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.time.Duration;

/**
 * 敏感操作证据追踪端口：主体级未消费证据索引与证据状态标记。
 *
 * <p>索引供工作租户切换 / 登出作废该主体全部未消费证据（B7）。状态标记按
 * (租户, 主体, 场景, 引用) 维度记录、值携带验证时的哈希：验证成功记
 * {@code MINTED:hash}、合法消费升格 {@code CONSUMED:hash}。守卫缺证据时按标记区分
 * §7 矩阵的三类原因——标记缺失 = EVIDENCE_MISSING、哈希一致 = EVIDENCE_CONSUMED、
 * 哈希不一致 = HASH_MISMATCH（参数被改的 GET+DEL 会销毁证据但不改写标记）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationEvidenceTracker {

    /**
     * 登记一条刚确认的证据归属，使主体级作废可以定位它。
     *
     * @param subject            主体
     * @param operationReference 操作引用
     * @param ttl                证据剩余有效期
     */
    void record(String subject, String operationReference, Duration ttl);

    /**
     * 标记一次验证成功产出证据（MINTED + 哈希）。
     *
     * @param tenantId           绑定租户（主体归属租户）
     * @param subject            主体
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param operationHash      操作哈希
     */
    void markMinted(String tenantId, String subject, String operationType,
                    String operationReference, String operationHash);

    /**
     * 把证据标记升格为已消费（CONSUMED + 哈希）。
     *
     * @param tenantId           绑定租户（主体归属租户）
     * @param subject            主体
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @param operationHash      操作哈希
     */
    void markConsumed(String tenantId, String subject, String operationType,
                      String operationReference, String operationHash);

    /**
     * 读取引用维度的证据标记。
     *
     * @param tenantId           绑定租户
     * @param subject            主体
     * @param operationType      场景名
     * @param operationReference 操作引用
     * @return 形如 {@code MINTED:<hash>} / {@code CONSUMED:<hash>}；无标记或 Redis
     *         不可用时返回 null
     */
    String marker(String tenantId, String subject, String operationType,
                  String operationReference);

    /**
     * 作废该主体全部未消费证据（任意租户）。
     *
     * @param subject 主体
     */
    void invalidateForSubject(String subject);
}
