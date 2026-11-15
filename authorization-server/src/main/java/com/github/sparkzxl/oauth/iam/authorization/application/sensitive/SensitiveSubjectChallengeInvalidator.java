package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

/**
 * 主体级挑战失效窄端口。
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public interface SensitiveSubjectChallengeInvalidator {

    /**
     * 作废该主体全部活跃挑战（任意工作租户），用于工作租户切换与登出。
     *
     * @param subject 主体
     */
    void invalidateForSubject(String subject);
}
