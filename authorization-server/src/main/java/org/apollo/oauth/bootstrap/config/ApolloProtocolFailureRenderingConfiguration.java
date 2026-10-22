package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.response.contract.DefaultProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.IamErrorStatusPolicy;
import com.github.sparkzxl.iam.core.response.contract.IamResponsePolicies;
import com.github.sparkzxl.iam.core.response.contract.OAuth2ResponseContracts;
import com.github.sparkzxl.iam.core.response.contract.OidcResponseContracts;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorCatalog;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorDescriptor;
import com.github.sparkzxl.iam.core.response.contract.ProtocolErrorExposure;
import com.github.sparkzxl.iam.core.response.contract.ProtocolResponseExtension;
import com.github.sparkzxl.iam.core.response.contract.ProtocolResponseFieldType;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyAssertionException;
import org.apollo.oauth.iam.authorization.application.exception.PasskeyChallengeException;
import org.apollo.oauth.iam.authorization.infrastructure.introspection.ApolloIntrospectionFieldContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * Apollo 协议错误渲染装配
 * </p>
 * <p>
 * 在标准目录之上提供中文协议描述和 Passkey 断言失败的可区分错误码，并把它注册进唯一的
 * {@link IamResponsePolicies}。错误渲染器按请求语言选择目录项；业务服务端未携带
 * {@code Accept-Language} 时使用中文默认，面向浏览器的请求仍可通过 {@code en-US} 返回英文。
 * </p>
 * <p>
 * 之所以需要新错误码：设备侧的旧 Passkey 不会因服务端撤销而消失，浏览器仍会提交它；若只返回通用失败，
 * 用户无法得知「需要先清理设备侧凭据」。状态策略对未登记的错误码默认返回 400，符合这类客户端可修复错误的语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Configuration
public class ApolloProtocolFailureRenderingConfiguration {

    /**
     * 标准协议错误目录 + Passkey 断言失败错误码。
     *
     * @return 协议错误目录
     */
    @Bean
    public ProtocolErrorCatalog apolloProtocolErrorCatalog() {
        // 委托标准目录而不是重建它：标准集合中存在同码多描述项（例如 server_error），
        // 直接交给 DefaultProtocolErrorCatalog 会触发 duplicate error descriptor 校验。
        ProtocolErrorCatalog standard = DefaultProtocolErrorCatalog.standard();
        return new ProtocolErrorCatalog() {
            @Override
            public ProtocolErrorDescriptor descriptor(String code) {
                ProtocolErrorDescriptor extension = englishOverrideDescriptors().get(code);
                return extension != null ? extension : standard.descriptor(code);
            }

            @Override
            public ProtocolErrorDescriptor descriptor(String code, Locale locale) {
                if (isChineseOrDefault(locale)) {
                    ProtocolErrorDescriptor chinese = chineseDescriptors().get(code);
                    if (chinese != null) {
                        return chinese;
                    }
                    return standard.descriptor(code, locale);
                }
                ProtocolErrorDescriptor english = englishOverrideDescriptors().get(code);
                return english != null ? english : standard.descriptor(code, locale);
            }

            @Override
            public Collection<ProtocolErrorDescriptor> descriptors() {
                Map<String, ProtocolErrorDescriptor> merged = new LinkedHashMap<>();
                for (ProtocolErrorDescriptor descriptor : standard.descriptors()) {
                    merged.put(descriptor.code(), descriptor);
                }
                merged.putAll(englishOverrideDescriptors());
                return Collections.unmodifiableCollection(merged.values());
            }

            @Override
            public Collection<ProtocolErrorDescriptor> descriptors(Locale locale) {
                if (!isChineseOrDefault(locale)) {
                    return descriptors();
                }
                Map<String, ProtocolErrorDescriptor> merged = new LinkedHashMap<>();
                for (ProtocolErrorDescriptor descriptor : standard.descriptors(locale)) {
                    merged.put(descriptor.code(), descriptor);
                }
                merged.putAll(chineseDescriptors());
                return Collections.unmodifiableCollection(merged.values());
            }
        };
    }

    /**
     * 使用 Apollo 协议错误目录创建响应策略唯一事实源。
     *
     * @param protocolErrorCatalog 协议错误目录
     * @return 响应策略
     */
    @Bean
    public IamResponsePolicies apolloIamResponsePolicies(ProtocolErrorCatalog protocolErrorCatalog) {
        return new IamResponsePolicies(protocolErrorCatalog,
                IamErrorStatusPolicy.standard(), protocolResponseExtensions());
    }

    /**
     * 登记宿主要承载的协议响应扩展字段。
     *
     * <p>内省活跃响应的 {@code tenant_id} 与 {@code aud} 是 IAM 侧做准入绑定（client / tenant /
     * scope / audience）必需的事实：未登记时框架渲染层按契约拒绝未知扩展，未贡献值时字段不出现，
     * 调用方据此 fail-closed。登记本身不产生任何字段，只有
     * {@link ApolloIntrospectionFieldContributor} 在受信调用方场景下才填入值。</p>
     *
     * @return 按字段名索引的扩展注册表
     */
    private static Map<String, ProtocolResponseExtension> protocolResponseExtensions() {
        Map<String, ProtocolResponseExtension> extensions = new LinkedHashMap<>();
        extensions.put(ApolloIntrospectionFieldContributor.TENANT_ID_FIELD,
                new ProtocolResponseExtension(OAuth2ResponseContracts.INTROSPECTION_ACTIVE_ENDPOINT,
                        ApolloIntrospectionFieldContributor.TENANT_ID_FIELD,
                        ProtocolResponseFieldType.STRING));
        extensions.put(ApolloIntrospectionFieldContributor.AUDIENCE_FIELD,
                new ProtocolResponseExtension(OAuth2ResponseContracts.INTROSPECTION_ACTIVE_ENDPOINT,
                        ApolloIntrospectionFieldContributor.AUDIENCE_FIELD,
                        ProtocolResponseFieldType.STRING));
        for (String claim : new String[] {"userType", "userTypeName"}) {
            extensions.put(claim, new ProtocolResponseExtension(OidcResponseContracts.USER_INFO_ENDPOINT,
                    claim, ProtocolResponseFieldType.STRING));
        }
        return extensions;
    }

    /**
     * 判断是否使用 Apollo 默认中文描述。
     *
     * @param locale 请求语言；{@code null} 表示服务端到服务端请求未声明语言
     * @return 中文或默认语言时返回 true
     */
    private static boolean isChineseOrDefault(Locale locale) {
        return locale == null || "zh".equalsIgnoreCase(locale.getLanguage());
    }

    /**
     * Apollo 中文协议描述。标准码与 Passkey 扩展码统一收敛，保证客户端不会拿到中英混用的错误解释。
     *
     * @return 覆盖描述清单
     */
    private static Map<String, ProtocolErrorDescriptor> chineseDescriptors() {
        Map<String, ProtocolErrorDescriptor> descriptors = new LinkedHashMap<>();
        put(descriptors, OAuth2ErrorCodes.SERVER_ERROR, "请求无法处理，请稍后重试", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_REQUEST,
                "请求缺少必要参数或格式无效", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_CLIENT, "客户端认证失败", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_GRANT, "授权许可无效或已过期", false);
        put(descriptors, OAuth2ErrorCodes.UNAUTHORIZED_CLIENT, "客户端无权使用该认证方式", false);
        put(descriptors, OAuth2ErrorCodes.UNSUPPORTED_GRANT_TYPE, "不支持该授权类型", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_SCOPE, "请求的 Scope 无效或超出授权范围", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_TOKEN, "访问令牌无效", false);
        put(descriptors, OAuth2ErrorCodes.INSUFFICIENT_SCOPE, "请求需要更高的权限", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_TARGET, "资源标识无效或不允许访问", false);
        put(descriptors, OAuth2ErrorCodes.UNSUPPORTED_RESPONSE_TYPE, "授权服务不支持该响应类型", false);
        put(descriptors, OAuth2ErrorCodes.UNSUPPORTED_TOKEN_TYPE, "不支持该令牌类型", false);
        put(descriptors, OAuth2ErrorCodes.ACCESS_DENIED, "资源所有者或授权服务拒绝了请求", false);
        put(descriptors, OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE,
                "授权服务暂时无法处理请求，请稍后重试", true);
        put(descriptors, OAuth2ErrorCodes.INTERACTION_REQUIRED, "请求需要用户交互", false);
        put(descriptors, OAuth2ErrorCodes.LOGIN_REQUIRED, "请求需要用户认证", false);
        put(descriptors, OAuth2ErrorCodes.CONSENT_REQUIRED, "请求需要用户授权确认", false);
        put(descriptors, OAuth2ErrorCodes.ACCOUNT_SELECTION_REQUIRED, "请求需要选择登录账号", false);
        put(descriptors, OAuth2ErrorCodes.NOT_FOUND, "登录交互或记录不存在", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_INTERACTION,
                "登录交互无效、已过期或已被使用", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_CREDENTIALS, "帐号或密码错误，请重试", false);
        put(descriptors, OAuth2ErrorCodes.ACCOUNT_DISABLED,
                "当前账号已停用，请联系管理员处理", false);
        put(descriptors, OAuth2ErrorCodes.ACCOUNT_LOCKED,
                "登录尝试次数过多，请稍后再试", true);
        put(descriptors, OAuth2ErrorCodes.SOCIAL_BIND_REQUIRED,
                "社交身份需要先完成绑定后才能登录", false);
        put(descriptors, OAuth2ErrorCodes.UNSUPPORTED_TYPE, "不支持该交互类型", false);
        put(descriptors, OAuth2ErrorCodes.INVALID_CODE, "一次性代码无效或已过期", false);
        put(descriptors, OAuth2ErrorCodes.IDENTITY_UNRESOLVED, "无法解析登录身份", false);
        put(descriptors, OAuth2ErrorCodes.CHALLENGE_NOT_FOUND,
                "Passkey 登录请求不存在或已过期，请重新发起登录", true);
        put(descriptors, OAuth2ErrorCodes.CHALLENGE_CONSUMED,
                "Passkey 登录请求已被使用或正在处理，请重新发起登录", true);
        put(descriptors, OAuth2ErrorCodes.CHALLENGE_LOCKED,
                "Passkey 登录请求已临时锁定，请稍后重试", true);
        put(descriptors, OAuth2ErrorCodes.CHALLENGE_EXPIRED,
                "Passkey 登录请求已过期，请重新发起登录", true);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_REQUIRED,
                "完成登录需要附加验证", false);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_CODE_INVALID, "验证码无效", false);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_COMMAND_REQUIRED,
                "当前交互不接受该验证完成命令", false);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_METHOD_MISMATCH,
                "验证方式与当前挑战不匹配", false);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_DELIVERY_FAILED,
                "验证码发送失败", true);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_RESEND_UNSUPPORTED,
                "当前验证方式不支持重新发送", false);
        put(descriptors, OAuth2ErrorCodes.VERIFICATION_ENROLLMENT_REQUIRED,
                "当前账号尚未绑定所需的附加验证方式", false);
        put(descriptors, PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                "该 Passkey 未被本服务识别，可能已在服务端失效或被其它环境注册；"
                        + "请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey 后重试", true);
        put(descriptors, PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                "该 Passkey 已在服务端撤销或停用；请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey，"
                        + "再重新注册或改用其它登录方式", true);
        put(descriptors, PasskeyAssertionException.CODE_ASSERTION_REJECTED,
                "Passkey 校验未通过，请重试；若反复失败请重新注册该设备的 Passkey", true);
        return Collections.unmodifiableMap(descriptors);
    }

    /**
     * 非 Chinese 请求下仍必须可区分的 Apollo 扩展错误。
     *
     * @return 英文扩展描述清单
     */
    private static Map<String, ProtocolErrorDescriptor> englishOverrideDescriptors() {
        Map<String, ProtocolErrorDescriptor> descriptors = new LinkedHashMap<>();
        put(descriptors, PasskeyAssertionException.CODE_CREDENTIAL_UNKNOWN,
                "This Passkey is not recognized by this service and may have been revoked; "
                        + "delete it from the device keychain before retrying", true);
        put(descriptors, PasskeyAssertionException.CODE_CREDENTIAL_NOT_ACTIVE,
                "This Passkey has been revoked or disabled on the server; delete it from the device "
                        + "keychain, then re-enroll or use another sign-in method", true);
        put(descriptors, PasskeyAssertionException.CODE_ASSERTION_REJECTED,
                "Passkey verification failed. Please retry; if it continues, re-enroll this device's Passkey",
                true);
        put(descriptors, PasskeyChallengeException.CODE_NOT_FOUND,
                "This Passkey sign-in request is no longer valid. Please start sign-in again", true);
        put(descriptors, PasskeyChallengeException.CODE_CONSUMED,
                "This Passkey sign-in request has already been used or is being processed. "
                        + "Please start sign-in again", true);
        put(descriptors, PasskeyChallengeException.CODE_EXPIRED,
                "This Passkey sign-in request has expired. Please start sign-in again", true);
        return Collections.unmodifiableMap(descriptors);
    }

    private static void put(Map<String, ProtocolErrorDescriptor> descriptors, String code,
                            String description, boolean retryable) {
        descriptors.put(code, new ProtocolErrorDescriptor(code, description, null,
                ProtocolErrorExposure.PUBLIC, retryable));
    }

}
