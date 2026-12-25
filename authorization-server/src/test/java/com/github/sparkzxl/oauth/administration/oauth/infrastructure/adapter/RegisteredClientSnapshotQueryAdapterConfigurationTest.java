package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import java.lang.reflect.Method;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationProtocolProfileRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientScopeMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * Registered客户端快照查询适配器配置测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
class RegisteredClientSnapshotQueryAdapterConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withPropertyValues("spark-iam.enabled=true")
            .withUserConfiguration(DatabaseRegisteredClientSnapshotQueryAdapter.class)
            .withBean(ApplicationRepository.class, () -> mock(ApplicationRepository.class))
            .withBean(ApplicationClientRepository.class, () -> mock(ApplicationClientRepository.class))
            .withBean(ApplicationClientScopeRepository.class, () -> mock(ApplicationClientScopeRepository.class))
            .withBean(ApplicationClientSecretRepository.class, () -> mock(ApplicationClientSecretRepository.class))
            .withBean(ApplicationClientPolicyRepository.class, () -> mock(ApplicationClientPolicyRepository.class))
            .withBean(ApplicationProtocolProfileRepository.class,
                    () -> mock(ApplicationProtocolProfileRepository.class));

    @Test
    void defaultsToDatabaseAdapterAfterMigration() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(RegisteredClientSnapshotQuery.class);
            assertThat(context).hasSingleBean(DatabaseRegisteredClientSnapshotQueryAdapter.class);
        });
    }

    @Test
    void protocolLookupMappersExplicitlyDisableTenantInterceptor() throws NoSuchMethodException {
        assertProtocolLookupIgnoresTenantLine(ApplicationClientScopeMapper.class,
                "listByAppIdForProtocol", String.class);
        assertProtocolLookupIgnoresTenantLine(ApplicationClientSecretMapper.class,
                "listUsableByAppIdForProtocol", String.class, java.time.LocalDateTime.class,
                java.time.LocalDateTime.class);
    }

    private void assertProtocolLookupIgnoresTenantLine(Class<?> mapperType, String methodName,
                                                       Class<?>... parameterTypes) throws NoSuchMethodException {
        Method method = mapperType.getMethod(methodName, parameterTypes);
        InterceptorIgnore interceptorIgnore = method.getAnnotation(InterceptorIgnore.class);
        assertThat(interceptorIgnore).isNotNull();
        assertEquals("true", interceptorIgnore.tenantLine());
    }
}
