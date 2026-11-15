package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

/**
 * 敏感操作挑战的组合存储端口。
 *
 * <p>为兼容既有装配保留组合入口；新代码应依赖具体窄端口：
 * {@link SensitiveChallengeLifecycleStore}、{@link SensitiveChallengeQuotaStore}、
 * {@link SensitiveSubjectChallengeInvalidator}、{@link TotpReplayGuard}，
 * 避免为只使用一项能力的调用方引入其余职责。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationChallengeStore extends SensitiveChallengeLifecycleStore,
        SensitiveChallengeQuotaStore, SensitiveSubjectChallengeInvalidator, TotpReplayGuard {
}
