package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.response.contract.DefaultProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorDescriptor;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorExposure;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyAssertionException;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyChallengeException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * Apollo 协议错误文案固化对照表
 * </p>
 * <p>
 * 错误处理轻量化 P1 第一项（error-handling-lightweight-plan-20261026.md §4.1）要求文案迁
 * ResourceBundle 前先固化迁移前后的逐条对照。本测试把目录当前渲染出的全部中文文案
 * （{@code null} 与 {@code zh} 语言）、全部英文覆写文案（{@code en} 语言）以及 retryable /
 * exposure 属性逐条钉死；迁移只允许改变文案的存放位置（Java 常量 → properties），
 * 不允许改变任何一条渲染结果。修改任何一条期望值都必须给出文案变更的明确理由。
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
     * 中文目录全量对照：code → [描述, 是否可重试]。
     *
     * <p>来源为 2026-10-26 迁移前 {@code ApolloProtocolFailureRenderingConfiguration#chineseDescriptors()}
     * 的逐条拷贝；顺序与登记顺序一致。</p>
     */
    private static Map<String, String[]> pinnedChinese() {
        Map<String, String[]> pinned = new LinkedHashMap<>();
        pin(pinned, OAuth2ErrorCodes.SERVER_ERROR, "请求无法处理，请稍后重试", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_REQUEST, "请求缺少必要参数或格式无效", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_CLIENT, "客户端认证失败", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_GRANT, "授权许可无效或已过期", false);
        pin(pinned, OAuth2ErrorCodes.UNAUTHORIZED_CLIENT, "客户端无权使用该认证方式", false);
        pin(pinned, OAuth2ErrorCodes.UNSUPPORTED_GRANT_TYPE, "不支持该授权类型", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_SCOPE, "请求的 Scope 无效或超出授权范围", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_TOKEN, "访问令牌无效", false);
        pin(pinned, OAuth2ErrorCodes.INSUFFICIENT_SCOPE, "请求需要更高的权限", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_TARGET, "资源标识无效或不允许访问", false);
        pin(pinned, OAuth2ErrorCodes.UNSUPPORTED_RESPONSE_TYPE, "授权服务不支持该响应类型", false);
        pin(pinned, OAuth2ErrorCodes.UNSUPPORTED_TOKEN_TYPE, "不支持该令牌类型", false);
        pin(pinned, OAuth2ErrorCodes.ACCESS_DENIED, "资源所有者或授权服务拒绝了请求", false);
        pin(pinned, OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE, "授权服务暂时无法处理请求，请稍后重试", true);
        pin(pinned, OAuth2ErrorCodes.INTERACTION_REQUIRED, "请求需要用户交互", false);
        pin(pinned, OAuth2ErrorCodes.LOGIN_REQUIRED, "请求需要用户认证", false);
        pin(pinned, OAuth2ErrorCodes.CONSENT_REQUIRED, "请求需要用户授权确认", false);
        pin(pinned, OAuth2ErrorCodes.ACCOUNT_SELECTION_REQUIRED, "请求需要选择登录账号", false);
        pin(pinned, OAuth2ErrorCodes.NOT_FOUND, "登录交互或记录不存在", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_INTERACTION, "登录交互无效、已过期或已被使用", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_STATE, "登录状态异常，请重新发起登录", true);
        pin(pinned, OAuth2ErrorCodes.INVALID_CREDENTIALS, "帐号或密码错误，请重试", false);
        pin(pinned, OAuth2ErrorCodes.ACCOUNT_DISABLED, "当前账号已停用，请联系管理员处理", false);
        pin(pinned, OAuth2ErrorCodes.ACCOUNT_LOCKED, "登录尝试次数过多，请稍后再试", true);
        pin(pinned, OAuth2ErrorCodes.SOCIAL_BIND_REQUIRED, "社交身份需要先完成绑定后才能登录", false);
        pin(pinned, OAuth2ErrorCodes.UNSUPPORTED_TYPE, "不支持该交互类型", false);
        pin(pinned, OAuth2ErrorCodes.INVALID_CODE, "一次性代码无效或已过期", false);
        pin(pinned, OAuth2ErrorCodes.IDENTITY_UNRESOLVED, "无法解析登录身份", false);
        pin(pinned, OAuth2ErrorCodes.CHALLENGE_NOT_FOUND, "Passkey 登录请求不存在或已过期，请重新发起登录", true);
        pin(pinned, OAuth2ErrorCodes.CHALLENGE_CONSUMED, "Passkey 登录请求已被使用或正在处理，请重新发起登录", true);
        pin(pinned, OAuth2ErrorCodes.CHALLENGE_LOCKED, "Passkey 登录请求已临时锁定，请稍后重试", true);
        pin(pinned, OAuth2ErrorCodes.CHALLENGE_EXPIRED, "Passkey 登录请求已过期，请重新发起登录", true);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_REQUIRED, "完成登录需要附加验证", false);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_CODE_INVALID, "验证码无效", false);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_COMMAND_REQUIRED, "当前交互不接受该验证完成命令", false);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_METHOD_MISMATCH, "验证方式与当前挑战不匹配", false);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_DELIVERY_FAILED, "验证码发送失败", true);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_RESEND_UNSUPPORTED, "当前验证方式不支持重新发送", false);
        pin(pinned, OAuth2ErrorCodes.VERIFICATION_ENROLLMENT_REQUIRED, "当前账号尚未绑定所需的附加验证方式", false);
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                "该 Passkey 未被本服务识别，可能已在服务端失效或被其它环境注册；"
                        + "请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey 后重试", true);
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                "该 Passkey 已在服务端撤销或停用；请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey，"
                        + "再重新注册或改用其它登录方式", true);
        pin(pinned, PasskeyAssertionException.CODE_ASSERTION_REJECTED,
                "Passkey 校验未通过，请重试；若反复失败请重新注册该设备的 Passkey", true);
        return pinned;
    }

    /**
     * 英文覆写对照：code → [描述, 是否可重试]。
     *
     * <p>只覆写必须在非中文请求下仍可区分的 7 条扩展码；其余英文文案继续来自框架标准目录。</p>
     */
    private static Map<String, String[]> pinnedEnglishOverrides() {
        Map<String, String[]> pinned = new LinkedHashMap<>();
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                "This Passkey is not recognized by this service and may have been revoked; "
                        + "delete it from the device keychain before retrying", true);
        pin(pinned, PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                "This Passkey has been revoked or disabled on the server; delete it from the device "
                        + "keychain, then re-enroll or use another sign-in method", true);
        pin(pinned, PasskeyAssertionException.CODE_ASSERTION_REJECTED,
                "Passkey verification failed. Please retry; if it continues, re-enroll this device's Passkey",
                true);
        pin(pinned, OAuth2ErrorCodes.INVALID_STATE,
                "Your sign-in state is no longer valid. Please start sign-in again", true);
        pin(pinned, PasskeyChallengeException.CODE_NOT_FOUND,
                "This Passkey sign-in request is no longer valid. Please start sign-in again", true);
        pin(pinned, PasskeyChallengeException.CODE_CONSUMED,
                "This Passkey sign-in request has already been used or is being processed. "
                        + "Please start sign-in again", true);
        pin(pinned, PasskeyChallengeException.CODE_EXPIRED,
                "This Passkey sign-in request has expired. Please start sign-in again", true);
        return pinned;
    }

    /**
     * 中文文案在默认语言（服务端到服务端未声明语言）与显式 {@code zh} 下逐条一致。
     */
    @Test
    void chineseMessagesMatchPinnedTableForDefaultAndChineseLocale() {
        Map<String, String[]> pinned = pinnedChinese();
        assertThat(pinned).hasSize(42);
        for (Map.Entry<String, String[]> entry : pinned.entrySet()) {
            String code = entry.getKey();
            String expectedDescription = entry.getValue()[0];
            boolean expectedRetryable = Boolean.parseBoolean(entry.getValue()[1]);
            ProtocolErrorDescriptor defaultLocale = catalog.descriptor(code, null);
            ProtocolErrorDescriptor chineseLocale = catalog.descriptor(code, Locale.SIMPLIFIED_CHINESE);
            assertThat(defaultLocale.description())
                    .as("code=%s 默认语言描述", code)
                    .isEqualTo(expectedDescription);
            assertThat(chineseLocale.description())
                    .as("code=%s zh 描述", code)
                    .isEqualTo(expectedDescription);
            assertThat(defaultLocale.retryable())
                    .as("code=%s 默认语言 retryable", code)
                    .isEqualTo(expectedRetryable);
            assertThat(defaultLocale.exposure())
                    .as("code=%s 暴露级别必须保持公开", code)
                    .isEqualTo(ProtocolErrorExposure.PUBLIC);
        }
    }

    /**
     * 英文覆写文案在 {@code en-US} 下逐条一致，且无 locale 查询（框架默认英文线）同样命中覆写。
     */
    @Test
    void englishOverridesMatchPinnedTable() {
        Map<String, String[]> pinned = pinnedEnglishOverrides();
        assertThat(pinned).hasSize(7);
        for (Map.Entry<String, String[]> entry : pinned.entrySet()) {
            String code = entry.getKey();
            String expectedDescription = entry.getValue()[0];
            boolean expectedRetryable = Boolean.parseBoolean(entry.getValue()[1]);
            assertThat(catalog.descriptor(code, Locale.forLanguageTag("en-US")).description())
                    .as("code=%s en-US 描述", code)
                    .isEqualTo(expectedDescription);
            assertThat(catalog.descriptor(code, Locale.forLanguageTag("en-US")).retryable())
                    .as("code=%s en-US retryable", code)
                    .isEqualTo(expectedRetryable);
            assertThat(catalog.descriptor(code).description())
                    .as("code=%s 无 locale 描述（英文默认线）", code)
                    .isEqualTo(expectedDescription);
        }
    }

    /**
     * 未覆写的英文文案必须原样回退框架标准目录（中文目录不得反向泄漏到英文线）。
     */
    @Test
    void nonOverriddenEnglishMessagesFallBackToStandardCatalog() {
        ProtocolErrorCatalog standard = DefaultProtocolErrorCatalog.standard();
        for (String code : new String[]{OAuth2ErrorCodes.INVALID_CLIENT,
                OAuth2ErrorCodes.INVALID_GRANT,
                OAuth2ErrorCodes.ACCOUNT_DISABLED,
                OAuth2ErrorCodes.CHALLENGE_LOCKED,
                OAuth2ErrorCodes.VERIFICATION_CODE_INVALID}) {
            assertThat(catalog.descriptor(code, Locale.forLanguageTag("en-US")).description())
                    .as("code=%s 未覆写时回退标准目录", code)
                    .isEqualTo(standard.descriptor(code).description());
        }
        // 中文目录存在而英文未覆写的码，取英文时不得返回中文文案。
        assertThat(catalog.descriptor(OAuth2ErrorCodes.ACCOUNT_LOCKED,
                Locale.forLanguageTag("en-US")).description())
                .isNotEqualTo("登录尝试次数过多，请稍后再试");
    }

    /**
     * 中文集合查询（descriptors(zh)）包含全部钉死条目且描述一致；英文集合同样包含全部英文覆写。
     */
    @Test
    void localeCollectionsContainPinnedEntries() {
        Map<String, ProtocolErrorDescriptor> zhByCode = new LinkedHashMap<>();
        for (ProtocolErrorDescriptor descriptor : catalog.descriptors(Locale.SIMPLIFIED_CHINESE)) {
            zhByCode.put(descriptor.code(), descriptor);
        }
        for (Map.Entry<String, String[]> entry : pinnedChinese().entrySet()) {
            assertThat(zhByCode).containsKey(entry.getKey());
            assertThat(zhByCode.get(entry.getKey()).description())
                    .as("descriptors(zh) code=%s 描述", entry.getKey())
                    .isEqualTo(entry.getValue()[0]);
        }

        Map<String, ProtocolErrorDescriptor> enByCode = new LinkedHashMap<>();
        for (ProtocolErrorDescriptor descriptor : catalog.descriptors()) {
            enByCode.put(descriptor.code(), descriptor);
        }
        for (Map.Entry<String, String[]> entry : pinnedEnglishOverrides().entrySet()) {
            assertThat(enByCode).containsKey(entry.getKey());
            assertThat(enByCode.get(entry.getKey()).description())
                    .as("descriptors() code=%s 描述", entry.getKey())
                    .isEqualTo(entry.getValue()[0]);
        }
    }

    private static void pin(Map<String, String[]> pinned, String code, String description, boolean retryable) {
        pinned.put(code, new String[]{description, String.valueOf(retryable)});
    }
}
