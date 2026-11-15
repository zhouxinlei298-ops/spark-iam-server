package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.response.contract.*;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection.ApolloIntrospectionFieldContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * <p>
 * Apollo 协议错误渲染装配
 * </p>
 * <p>
 * 框架标准目录已内置中英文案（iam-core protocol-errors_zh + Java 内英文默认）；宿主经
 * {@link ResourceBundleProtocolErrorCatalog} 只声明自有多语言契约——扩展错误码与有意覆写的
 * properties 文件（{@code i18n/apollo-protocol-errors_<locale>.properties}），命中即覆写、
 * 未命中回落框架文案，新增语言只需加文件。服务端到服务端请求未声明语言时默认中文。
 * </p>
 * <p>
 * 防漂移：宿主束的键应限于宿主扩展码（当前为 Passkey 断言失败的三个可区分错误码）与显式声明的
 * 框架码覆写白名单，由 {@code ApolloProtocolErrorMessagesPinnedTest} 的键域校验锁死；
 * 框架标准文案不得在此复制维护。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
@Configuration
public class ApolloProtocolFailureRenderingConfiguration {

    /**
     * 宿主扩展码文案资源束基础名（classpath 相对，不含语言后缀与 .properties）。
     */
    private static final String HOST_ERROR_BUNDLE = "i18n/apollo-protocol-errors";

    /**
     * 标准目录 + 宿主扩展码多语言覆写目录。
     *
     * @return 协议错误目录
     */
    @Bean
    public ProtocolErrorCatalog apolloProtocolErrorCatalog() {
        return ResourceBundleProtocolErrorCatalog.overStandard()
                .bundle(HOST_ERROR_BUNDLE)
                .classLoader(ApolloProtocolFailureRenderingConfiguration.class.getClassLoader())
                .defaultLocale(Locale.SIMPLIFIED_CHINESE)
                .build();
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

}
