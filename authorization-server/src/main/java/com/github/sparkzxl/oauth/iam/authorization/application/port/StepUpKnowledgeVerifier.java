package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * 步进知识因子校验端口（0013 方案 §3.5）：挑战内密码再验证的账号侧校验。
 *
 * <p>实现在 principal 域（与登录同源 UserRepository + PasswordUtils），authorization 域
 * 应用服务不得直接依赖 principal 域仓储，必须经本端口（与 EnterpriseUserLookup 消循环
 * 同一手法）。登录侧账户锁定不联动（裁决 D2：防「偷会话者故意错密锁号」的跨向量 DoS）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-13
 */
public interface StepUpKnowledgeVerifier {

    /**
     * 校验步进密码。
     *
     * @param homeTenantId 主体归属租户
     * @param userId       主体数字用户 id
     * @param rawPassword  明文密码（仅用于 BCrypt 匹配，不落日志）
     * @return 校验结果
     */
    KnowledgeVerificationResult verify(String homeTenantId, long userId, String rawPassword);

    /**
     * 校验结果。
     */
    enum KnowledgeVerificationResult {

        /**
         * 密码匹配，账号状态可用。
         */
        VERIFIED,

        /**
         * 密码不匹配（计次进入共享 5 次预算）。
         */
        INVALID_CREDENTIAL,

        /**
         * 账号状态不可用（禁用/不存在）：fail-closed 且不计尝试次数——状态问题重试无意义。
         */
        ACCOUNT_UNAVAILABLE
    }
}
