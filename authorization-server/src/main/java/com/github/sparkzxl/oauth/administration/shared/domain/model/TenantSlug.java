package com.github.sparkzxl.oauth.administration.shared.domain.model;

import java.util.regex.Pattern;

/**
 * 公开租户标识（tenant slug）规则。
 *
 * <p>租户标识会被直接拼进交互页 URL（{@code /tenant/{tenant}/auth/...}）与前端登记表的 base-path 模板，
 * 因此只允许 URL 安全字符：字母或数字开头，后接字母、数字、下划线或短横线，最长 64 位。</p>
 *
 * <p>该规则是**建租户时的约束**：创建/修改租户只允许写入合法标识，运行期不再重复做格式校验；
 * 需要拼装 URL 的边界（前端登记表、应用端点展示）仍复用它做最后一道形状检查，
 * 避免任何来源绕过建租户入口写入非法标识后产出畸形地址。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-11
 */
public final class TenantSlug {

    private static final Pattern PATTERN = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{0,63}");

    private TenantSlug() {
    }

    /**
     * 判断是否为合法公开租户标识。
     *
     * @param value 租户标识
     * @return 合法返回 true
     */
    public static boolean isValid(String value) {
        return value != null && PATTERN.matcher(value).matches();
    }
}
