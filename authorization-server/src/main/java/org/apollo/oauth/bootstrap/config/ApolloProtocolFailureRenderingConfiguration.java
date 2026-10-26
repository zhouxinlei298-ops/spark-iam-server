package org.apollo.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.response.contract.*;
import org.apollo.oauth.iam.authorization.infrastructure.introspection.ApolloIntrospectionFieldContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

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
 * 文案存放于 {@code src/main/resources/i18n/apollo-protocol-errors_zh.properties}（中文全量）
 * 与 {@code apollo-protocol-errors_en.properties}（英文覆写）两份 ResourceBundle properties，
 * 经 {@link ProtocolErrorCatalog} 的 locale 机制生效；目录装配保持「中文优先、英文回退标准目录」
 * 的选择逻辑不变。文案变更必须同步 {@code ApolloProtocolErrorMessagesPinnedTest} 的固化对照表。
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
     * 中文文案资源（classpath 相对路径）。
     */
    private static final String CHINESE_RESOURCE = "i18n/apollo-protocol-errors_zh.properties";

    /**
     * 英文覆写文案资源（classpath 相对路径）。
     */
    private static final String ENGLISH_RESOURCE = "i18n/apollo-protocol-errors_en.properties";

    /**
     * 可重试标记键后缀；缺省视为不可重试。
     */
    private static final String RETRYABLE_SUFFIX = ".retryable";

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
        return DescriptorCache.CHINESE;
    }

    /**
     * 非 Chinese 请求下仍必须可区分的 Apollo 扩展错误。
     *
     * @return 英文扩展描述清单
     */
    private static Map<String, ProtocolErrorDescriptor> englishOverrideDescriptors() {
        return DescriptorCache.ENGLISH;
    }

    /**
     * 从 classpath properties 加载描述符；文件缺失、条目空白或存在孤立可重试标记时启动即失败。
     *
     * @param resource properties 资源路径
     * @return 以错误码为键的只读描述符表，顺序与文件一致
     */
    private static Map<String, ProtocolErrorDescriptor> loadDescriptors(String resource) {
        try (InputStream stream = ApolloProtocolFailureRenderingConfiguration.class.getClassLoader()
                .getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("协议错误文案资源缺失: " + resource);
            }
            // 显式 UTF-8：JDK 8 的 ResourceBundle 默认按 ISO-8859-1 读取 properties，中文会乱码。
            ResourceBundle bundle = new PropertyResourceBundle(utf8Reader(stream));
            for (String key : bundle.keySet()) {
                if (key.endsWith(RETRYABLE_SUFFIX) && !bundle.containsKey(
                        key.substring(0, key.length() - RETRYABLE_SUFFIX.length()))) {
                    throw new IllegalStateException("协议错误文案存在孤立可重试标记: " + resource + "#" + key);
                }
            }
            Map<String, ProtocolErrorDescriptor> descriptors = new LinkedHashMap<>();
            for (String key : bundle.keySet()) {
                if (key.endsWith(RETRYABLE_SUFFIX)) {
                    continue;
                }
                String description = bundle.getString(key);
                if (description == null || description.trim().isEmpty()) {
                    throw new IllegalStateException("协议错误文案为空: " + resource + "#" + key);
                }
                boolean retryable = bundle.containsKey(key + RETRYABLE_SUFFIX)
                        && Boolean.parseBoolean(bundle.getString(key + RETRYABLE_SUFFIX));
                descriptors.put(key, new ProtocolErrorDescriptor(key, description, null,
                        ProtocolErrorExposure.PUBLIC, retryable));
            }
            if (descriptors.isEmpty()) {
                throw new IllegalStateException("协议错误文案为空文件: " + resource);
            }
            return Collections.unmodifiableMap(descriptors);
        } catch (IOException ex) {
            throw new IllegalStateException("协议错误文案资源读取失败: " + resource, ex);
        }
    }

    private static Reader utf8Reader(InputStream stream) {
        return new InputStreamReader(stream, StandardCharsets.UTF_8);
    }

    /**
     * 描述符缓存：类加载时读一次 properties，避免目录每次查询都重新解析文件。
     */
    private static final class DescriptorCache {

        private static final Map<String, ProtocolErrorDescriptor> CHINESE =
                loadDescriptors(CHINESE_RESOURCE);

        private static final Map<String, ProtocolErrorDescriptor> ENGLISH =
                loadDescriptors(ENGLISH_RESOURCE);

        private DescriptorCache() {
        }
    }
}
