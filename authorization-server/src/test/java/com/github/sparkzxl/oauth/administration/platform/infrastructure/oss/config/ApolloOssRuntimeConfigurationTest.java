package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSealedCredentialStore;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

/**
 * OSS运行时服务身份从Spring应用名派生的启动校验。
 *
 * @author zhouxinlei
 * @since 2026-10-21
 */
class ApolloOssRuntimeConfigurationTest {

    private ApolloOssRuntimeConfiguration configuration;

    @BeforeEach
    void setUp() {
        configuration = new ApolloOssRuntimeConfiguration();
    }

    @Test
    void applicationNameIsUsedAsPublishedServiceIdentity() {
        ApolloOssProperties properties = new ApolloOssProperties();
        properties.getRuntime().setEnvironment("local");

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

        assertThatCode(() -> configuration.apolloOssPublishedRuntime(
                mock(OssExecutorFactoryContext.class),
                properties,
                mock(OssSealedCredentialStore.class),
                " ")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("OSS运行服务身份未配置");
    }

    @Test
    void missingPublicationSnapshotDoesNotMakeCoreApplicationOutOfService() {
        ApolloOssProperties properties = new ApolloOssProperties();
        properties.getRuntime().setEnvironment("local");
        OssPublishedRuntime runtime = configuration.apolloOssPublishedRuntime(
                mock(OssExecutorFactoryContext.class),
                properties,
                mock(OssSealedCredentialStore.class),
                "spark-iam-server");

        Health health = configuration.apolloOssRuntimeHealth(runtime).health();

        assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN);
        assertThat(health.getDetails())
                .containsEntry("effectiveVersion", 0L)
                .doesNotContainKey("sha256")
                .doesNotContainKey("validUntil");
    }
}
