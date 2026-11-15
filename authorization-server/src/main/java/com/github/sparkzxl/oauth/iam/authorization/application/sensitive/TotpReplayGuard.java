package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

/**
 * TOTP 凭证级同码防重放窄端口。
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public interface TotpReplayGuard {

    /**
     * 占位一次动态码；窗口内重复返回 false。
     *
     * @param credentialId TOTP 凭证主键
     * @param code         动态码
     * @param windowMillis 接受窗口毫秒；必须覆盖校验器允许的完整时间步范围
     * @return 首次出现返回 true；窗口内重复返回 false
     * @throws IllegalArgumentException windowMillis 非正时抛出
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean tryAcquireTotpReplayGuard(String credentialId, String code, long windowMillis);
}
