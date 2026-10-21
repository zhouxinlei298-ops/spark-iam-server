package org.apollo.oauth.administration.platform.infrastructure.oss.config;

import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import org.apollo.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

/**
 * OSS运行时服务身份从Spring应用名派生的启动校验。
 *
 * @author zhouxinlei
 * @since 2026-10-21
 */
class ApolloOssRuntimeConfigurationTest {

    @Test
    void applicationNameIsUsedAsPublishedServiceIdentity() {
        ApolloOssProperties properties = new ApolloOssProperties();
        properties.getRuntime().setEnvironment("local");
        ApolloOssRuntimeConfiguration configuration = new ApolloOssRuntimeConfiguration();

        assertThatCode(() -> configuration.apolloOssPublishedRuntime(
                mock(OssExecutorFactoryContext.class),
                properties,
                mock(OssSealedCredentialStore.class),
                "spark-iam-server")).doesNotThrowAnyException();
    }

    @Test
    void missingApplicationNameFailsBeforeRuntimeCreation() {
        ApolloOssProperties properties = new ApolloOssProperties();
        properties.getRuntime().setEnvironment("local");
        ApolloOssRuntimeConfiguration configuration = new ApolloOssRuntimeConfiguration();

        assertThatCode(() -> configuration.apolloOssPublishedRuntime(
                mock(OssExecutorFactoryContext.class),
                properties,
                mock(OssSealedCredentialStore.class),
                " ")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("OSS运行服务身份未配置");
    }
}
