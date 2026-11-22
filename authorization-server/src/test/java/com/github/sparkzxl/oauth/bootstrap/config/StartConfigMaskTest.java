package com.github.sparkzxl.oauth.bootstrap.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 请求日志口令打码行为锁定。
 *
 * <p>002 评审发现历史实现把捕获组（值）留在原位，密码明文仍进日志；本测试锁定
 * 「键保留、值整体替换为 ******」的契约，防止回归。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-22
 */
public class StartConfigMaskTest {

    @Test
    public void shouldMaskPasswordValueAndKeepKey() {
        String params = "{\"admin\":{\"username\":\"admin\",\"password\":\"SuperSecret123\"},\"name\":\"x\"}";
        String masked = StartConfig.maskSensitiveParams(params);
        assertThat(masked)
                .doesNotContain("SuperSecret123")
                .contains("\"password\":\"******\"")
                .contains("\"username\":\"admin\"");
    }

    @Test
    public void shouldMaskClientSecretCaseInsensitively() {
        String params = "{\"clientSecret\":\"abc\",\"ClientSecret\":\"DEF\"}";
        String masked = StartConfig.maskSensitiveParams(params);
        assertThat(masked).doesNotContain("abc").doesNotContain("DEF").contains("******");
    }

    @Test
    public void shouldKeepNonSensitiveParamsUntouched() {
        String params = "{\"name\":\"中文名称\",\"size\":12,\"tokenType\":\"Bearer\"}";
        String masked = StartConfig.maskSensitiveParams(params);
        // tokenType 不应被 token 规则误伤（键边界由引号界定）
        assertThat(masked).contains("\"tokenType\":\"Bearer\"");
    }

    @Test
    public void shouldReturnBlankAsIs() {
        assertThat(StartConfig.maskSensitiveParams(null)).isNull();
        assertThat(StartConfig.maskSensitiveParams("")).isEmpty();
    }
}
