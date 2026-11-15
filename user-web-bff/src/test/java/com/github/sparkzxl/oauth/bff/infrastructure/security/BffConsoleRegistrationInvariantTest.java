package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Console 客户端不变量（A-01，2026-11-05 确认）：**console 恒为 master**。
 *
 * <p>该不变量有三处载体，任何一处被改都会让 console 受众面错位：</p>
 * <ol>
 * <li>数据侧：console resource 只允许绑 app {@code master}（SQL 0009 的
 * SECTION 1c/6.2b 双向校验）；</li>
 * <li>BFF：默认 {@code registrationId} 必须是 master；</li>
 * <li>AS：`/admin/**` 判定要求主体 {@code userType=master}。</li>
 * </ol>
 *
 * <p>本测试锁第 2 点：有人把默认 registrationId 改成其它值时立即失败，而不是等到
 * 上线后「控制台登录拿到的是非 master 应用令牌」才发现。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class BffConsoleRegistrationInvariantTest {

    @Test
    void defaultRegistrationIdMustBeMaster() {
        BffProperties properties = new BffProperties();
        assertEquals(OauthConstant.APP_ID_MASTER, properties.getRegistrationId(),
                "console 恒为 master：BFF 默认 registrationId 不得改为其它应用");
    }

    @Test
    void consoleResourceAndScopesHaveSafeDefaults() {
        BffProperties properties = new BffProperties();
        // resource 默认空（未配置时不伪造参数，由 AS 侧拒绝——fail-closed 而非静默放宽）
        assertTrue(properties.getConsoleResource() == null || properties.getConsoleResource().isEmpty(),
                "console resource 默认必须为空，部署显式配置");
        assertFalse(properties.getConsoleScopes().isEmpty(),
                "console scopes 默认必须包含 iam.admin.read/write/platform（登录显式请求）");
        assertTrue(properties.getConsoleScopes().contains("iam.admin.read"));
        assertTrue(properties.getConsoleScopes().contains("iam.admin.write"));
        assertTrue(properties.getConsoleScopes().contains("iam.admin.platform"));
    }
}
