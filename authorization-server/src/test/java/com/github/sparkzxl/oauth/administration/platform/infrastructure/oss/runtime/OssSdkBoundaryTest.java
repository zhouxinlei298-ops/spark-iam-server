package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime;

import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证Center使用收敛后的SDK，发布协议和凭据解析不再由框架提供。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssSdkBoundaryTest {

    @Test
    void sdkDoesNotExposeApolloPublicationOrCredentialContracts() throws Exception {
        String[] movedTypes = {
                "distribution.OssPublishedRuntime",
                "distribution.OssRuntimeSnapshot",
                "distribution.OssSnapshotCodec",
                "secret.OssSecretResolver",
                "secret.OssCredentials",
                "secret.LocalOssSecretResolver",
                "secret.EnvironmentOssSecretResolver",
                "secret.FileOssSecretResolver",
                "secret.EncryptedFileOssSecretResolver"
        };
        for (String movedType : movedTypes) {
            assertThatThrownBy(() -> Class.forName("com.github.sparkzxl.oss." + movedType))
                    .isInstanceOf(ClassNotFoundException.class);
        }
        OssExecutorFactoryContext.class.getMethod("requireConfigurationSnapshot");
        assertThatThrownBy(
                () ->
                        OssExecutorFactoryContext.class.getMethod(
                                "refresh",
                                long.class,
                                java.util.List.class,
                                java.time.Instant.class))
                .isInstanceOf(NoSuchMethodException.class);
    }
}
