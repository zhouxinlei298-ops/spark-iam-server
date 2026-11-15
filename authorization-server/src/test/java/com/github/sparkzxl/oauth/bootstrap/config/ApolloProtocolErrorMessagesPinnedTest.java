package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorDescriptor;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyAssertionException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * Apollo 宿主扩展错误码文案固化与键域守卫
 * </p>
 * <p>
 * 框架标准码文案已归位框架侧（iam-core protocol-errors_zh + 英文默认，由框架
 * DefaultProtocolErrorCatalogLocalizationTest 固化）；宿主只固化自有的 Passkey 扩展码，
 * 并锁死「宿主束键 ⊆ 宿主扩展码 ∪ 覆写白名单（当前为空）」——复制框架文案或乱注册
 * 框架码直接构建期红。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-26
 */
class ApolloProtocolErrorMessagesPinnedTest {

    private final ProtocolErrorCatalog catalog =
            new ApolloProtocolFailureRenderingConfiguration().apolloProtocolErrorCatalog();

    /**
     * 宿主扩展码中文文案（逐字沿用 2026-10-26 迁移前文本）。
     */
    private static Map<String, String> pinnedChinese() {
        Map<String, String> pinned = new LinkedHashMap<>();
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                "该 Passkey 未被本服务识别，可能已在服务端失效或被其它环境注册；请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey 后重试");
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                "该 Passkey 已在服务端撤销或停用；请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey，再重新注册或改用其它登录方式");
        pin(pinned, PasskeyAssertionException.CODE_ASSERTION_REJECTED,
                "Passkey 校验未通过，请重试；若反复失败请重新注册该设备的 Passkey");
        return pinned;
    }

    private static void pin(Map<String, String> pinned, String code, String description) {
        pinned.put(code, description);
    }

    @Test
    void hostExtensionTextsResolveInBothLocalesWithChineseDefault() {
        for (Map.Entry<String, String> entry : pinnedChinese().entrySet()) {
            String code = entry.getKey();
            assertThat(catalog.descriptor(code).description())
                    .as("code=%s 默认语言（中文）描述", code)
                    .isEqualTo(entry.getValue());
            assertThat(catalog.descriptor(code, Locale.forLanguageTag("zh-CN")).description())
                    .as("code=%s zh 描述", code)
                    .isEqualTo(entry.getValue());
        }
    }

    @Test
    void frameworkCodesResolveFromFrameworkCatalogInComposition() {
        // 组合目录回落框架文案的代表位抽查（完整 38 条固化在框架测试）
        assertThat(catalog.descriptor("invalid_client", Locale.forLanguageTag("zh-CN")).description())
                .isEqualTo("客户端认证失败");
        assertThat(catalog.descriptor("invalid_client").description())
                .as("无语言请求默认中文")
                .isEqualTo("客户端认证失败");
        assertThat(catalog.descriptor("invalid_client", Locale.forLanguageTag("en-US")).description())
                .isEqualTo("Client authentication failed");
    }

    @Test
    void hostBundleKeysStayWithinExtensionScope() throws Exception {
        Set<String> allowed = pinnedChinese().keySet();
        for (String resource : new String[] {"i18n/apollo-protocol-errors_zh.properties",
                "i18n/apollo-protocol-errors_en.properties"}) {
            Set<String> keys = new HashSet<>();
            try (InputStream stream = getClass().getClassLoader().getResourceAsStream(resource)) {
                Properties properties = new Properties();
                properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (String name : properties.stringPropertyNames()) {
                    if (!name.trim().isEmpty()) {
                        keys.add(name);
                    }
                }
            }
            assertThat(keys).as(resource + " 键域").isSubsetOf(allowed);
            assertThat(keys).as(resource + " 不得为空").isNotEmpty();
        }
    }
}
