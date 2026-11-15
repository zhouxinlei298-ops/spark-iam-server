package com.github.sparkzxl.oauth.administration.oauth.application.port;

/**
 * <p>
 * OAuth 凭据认证失败防护端口。
 * </p>
 *
 * <p>调用方使用可信租户、客户端标识和凭据标识解析一次防护上下文，再由认证流程记录失败或成功。
 * 端口实现必须失败关闭：策略缺失、防护状态不可用或写入未确认时抛出异常，不允许退化为无防护认证。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24
 * @see ApplicationCredentialAttemptProtector
 */
public interface CredentialAttemptProtectionPort {

    /**
     * 解析一次凭据认证的防护上下文。
     *
     * @param tenantId             可信客户端归属的租户 ID
     * @param appId                可信客户端标识，当前认证流程传入 clientId
     * @param credentialIdentifier 用户名等非秘密凭据标识
     * @return 本次认证专用的防护上下文
     * @throws IllegalStateException 参数无效或应用防护策略缺失时抛出
     */
    AttemptProtection resolve(String tenantId, String appId, String credentialIdentifier);

    /**
     * 单次凭据认证的锁定判定与状态转换上下文。
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-24
     */
    interface AttemptProtection {

        /**
         * 判断当前凭据标识是否已触发锁定。
         *
         * @return 已锁定返回 {@code true}；未锁定返回 {@code false}
         * @throws IllegalStateException 防护状态不可用时抛出
         */
        boolean isLocked();

        /**
         * 获取锁定剩余时间。
         *
         * @return 剩余秒数；实现无法提供独立剩余时长时默认返回 {@code 0}
         */
        default long lockRemainingSeconds() {
            return 0L;
        }

        /**
         * 记录一次凭据认证失败，并在达到应用策略阈值后建立锁定。
         *
         * @throws IllegalStateException 防护状态写入失败或写入结果未确认时抛出
         */
        void recordFailure();

        /**
         * 记录一次凭据认证成功，并清除该凭据标识的失败窗口与锁定状态。
         *
         * @throws IllegalStateException 防护状态写入失败或写入结果未确认时抛出
         */
        void recordSuccess();
    }
}
