package com.github.sparkzxl.oauth.bff.domain.policy;

import com.github.sparkzxl.iam.core.oauth2.OidcPrompts;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * 管理端登录入口接受的 OIDC prompt 白名单。
 *
 * <p>管理端 BFF 登录只承载两类受控触发：{@code prompt=login}（强制重新认证）与
 * {@code prompt=consent}（强制授权确认，供 Consent 与拒绝授权场景使用）。两者复用同一条受控登录事务，
 * 不新增旁路。其余取值（如 {@code none}、{@code select_account}）以及任何白名单外的取值一律 fail-closed，
 * 由入口按 400 拒绝，不把未核定语义透传到授权端点。</p>
 *
 * <p>白名单按**单值精确匹配**：本入口的唯一调用方是管理端前端的 {@code startManagementAuthorization}，
 * 它只发送一个取值；OIDC 允许的空格分隔多值列表（如 {@code login consent}）不在已核定范围内，
 * 同样按 400 拒绝，避免把未测过的组合语义透传到授权端点。取值仅做首尾空白裁剪。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-11
 */
public final class BffPromptPolicy {

    private static final Set<String> SUPPORTED_PROMPTS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(OidcPrompts.LOGIN, OidcPrompts.CONSENT)));

    private BffPromptPolicy() {
    }

    /**
     * 判断 prompt 取值是否命中白名单。
     *
     * @param prompt 请求携带的 prompt 参数，允许空值
     * @return 空白或裁剪后精确等于已核定取值时返回 true
     */
    public static boolean supports(String prompt) {
        if (StringUtils.isBlank(prompt)) {
            return true;
        }
        return SUPPORTED_PROMPTS.contains(prompt.trim());
    }

    /**
     * 裁剪 prompt 取值。
     *
     * @param prompt 请求携带的 prompt 参数
     * @return 裁剪后的取值；空白输入返回 null
     */
    public static String normalize(String prompt) {
        if (StringUtils.isBlank(prompt)) {
            return null;
        }
        return prompt.trim();
    }
}
