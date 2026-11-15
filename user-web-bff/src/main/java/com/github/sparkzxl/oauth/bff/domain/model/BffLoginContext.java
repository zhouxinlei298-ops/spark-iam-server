package com.github.sparkzxl.oauth.bff.domain.model;

import java.util.Objects;
import com.github.sparkzxl.oauth.bff.domain.policy.BffPromptPolicy;

/**
 * 与授权 state 绑定的可信登录意图，恢复时保留原有 prompt 安全要求。
 *
 * @author zhouxinlei
 * @since 2026-10-17
 */
public final class BffLoginContext {
    private final String returnTo;
    private final String prompt;

    /**
     * 创建登录意图。
     * @param returnTo 已归一化的站内返回路径
     * @param prompt 已核定的登录要求，空值表示允许标准 SSO
     */
    public BffLoginContext(String returnTo, String prompt) {
        this.returnTo = Objects.requireNonNull(returnTo, "returnTo");
        if (!BffPromptPolicy.supports(prompt)) {
            throw new IllegalArgumentException("Unsupported BFF login prompt");
        }
        this.prompt = BffPromptPolicy.normalize(prompt);
    }

    /** @return 原登录返回路径 */
    public String returnTo() {
        return returnTo;
    }

    /** @return 原登录 prompt，允许为空 */
    public String prompt() {
        return prompt;
    }
}
