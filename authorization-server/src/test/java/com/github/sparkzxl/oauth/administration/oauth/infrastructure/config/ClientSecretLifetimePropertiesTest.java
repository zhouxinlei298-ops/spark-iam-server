package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import java.time.Duration;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 客户端密钥最长寿命配置默认值与绑定测试。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
class ClientSecretLifetimePropertiesTest {

    @Test
    void defaultsTo180Days() {
        ClientSecretLifetimeProperties properties = new ClientSecretLifetimeProperties();

        assertThat(properties.maxLifetime()).isEqualTo(Duration.ofDays(180));
        assertThat(properties.rotationGrace()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void bindsMaxLifetimeFromServerConfiguration() {
        ClientSecretLifetimeProperties properties = new Binder(new MapConfigurationPropertySource(
                Collections.singletonMap("spark.iam.client-secret.max-lifetime", "90d")))
                .bind("spark.iam.client-secret", Bindable.of(ClientSecretLifetimeProperties.class)).get();

        assertThat(properties.maxLifetime()).isEqualTo(Duration.ofDays(90));
    }

    @Test
    void bindsRotationGraceFromServerConfiguration() {
        ClientSecretLifetimeProperties properties = new Binder(new MapConfigurationPropertySource(
                Collections.singletonMap("spark.iam.client-secret.rotation-grace", "7d")))
                .bind("spark.iam.client-secret", Bindable.of(ClientSecretLifetimeProperties.class)).get();

        assertThat(properties.rotationGrace()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void rejectsNonPositiveMaxLifetime() {
        ClientSecretLifetimeProperties properties = new ClientSecretLifetimeProperties();
        properties.setMaxLifetime(Duration.ZERO);

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsNonPositiveRotationGrace() {
        ClientSecretLifetimeProperties properties = new ClientSecretLifetimeProperties();
        properties.setRotationGrace(Duration.ZERO);

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsRotationGraceExceedingMaxLifetime() {
        ClientSecretLifetimeProperties properties = new ClientSecretLifetimeProperties();
        properties.setMaxLifetime(Duration.ofDays(30));
        properties.setRotationGrace(Duration.ofDays(31));

        assertThatThrownBy(properties::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptsRotationGraceEqualToMaxLifetime() {
        ClientSecretLifetimeProperties properties = new ClientSecretLifetimeProperties();
        properties.setMaxLifetime(Duration.ofDays(30));
        properties.setRotationGrace(Duration.ofDays(30));

        properties.validate();
    }
}
