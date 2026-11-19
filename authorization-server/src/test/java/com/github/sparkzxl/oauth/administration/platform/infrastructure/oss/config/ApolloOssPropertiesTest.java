package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.StreamUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 本地OSS配置完整绑定验证；不输出或断言真实凭据内容。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloOssPropertiesTest {

    @Test
    void localBootstrapOssConfigurationBindsToCompleteProperties() throws IOException {
        MockEnvironment environment = new MockEnvironment();
        ByteArrayResource resource;
        try (InputStream stream = new ClassPathResource("bootstrap-local.yml").getInputStream()) {
            resource = new ByteArrayResource(StreamUtils.copyToByteArray(stream));
        }
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("bootstrap-local", resource);
        sources.forEach(environment.getPropertySources()::addFirst);

        ApolloOssProperties properties =
                Binder.get(environment)
                        .bind("spark.iam.oss", Bindable.of(ApolloOssProperties.class))
                        .get();

        assertThat(properties.getBucketCheck().isEnabled()).isTrue();
        assertThat(properties.getBucketCheck().getPollIntervalMs()).isEqualTo(5000L);
        assertThat(properties.getPublication().isEnabled()).isTrue();
        assertThat(properties.getPublication().getPollIntervalMs()).isEqualTo(5000L);
        assertThat(properties.getUploadCleanup().getIntervalMs()).isEqualTo(60000L);
        assertThat(properties.getRuntime().isEnabled()).isTrue();
        // bootstrap-local.yml 已对齐实际生效值：Nacos bootstrap 属性优先级高于本地文件，
        // 本地声明 local 不会生效，实际环境取 Nacos spark-user-iam.yaml 的 dev。
        assertThat(properties.getRuntime().getEnvironment()).isEqualTo("dev");
        assertThat(properties.getRuntime().getDataId()).isEqualTo("spark-oss-config.yaml");
    }
}
