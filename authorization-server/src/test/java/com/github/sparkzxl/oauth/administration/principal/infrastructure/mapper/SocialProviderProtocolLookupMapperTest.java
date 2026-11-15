package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 社交提供方协议LookupMapper测试。
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
class SocialProviderProtocolLookupMapperTest {

    @Test
    void protocolLookupMappersExplicitlyDisableTenantInterceptor() throws NoSuchMethodException {
        assertTenantLineIgnored(SocialProviderConfigMapper.class, "findEnabledByPublicIdForProtocol", String.class);
        assertTenantLineIgnored(SocialProviderConfigMapper.class, "listEnabledByTenantIdForProtocol", String.class);
        assertTenantLineIgnored(SocialProviderMapper.class, "findEnabledByIdForProtocol", Long.class);
    }

    private void assertTenantLineIgnored(Class<?> mapperType, String methodName, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        Method method = mapperType.getMethod(methodName, parameterTypes);
        InterceptorIgnore interceptorIgnore = method.getAnnotation(InterceptorIgnore.class);
        assertThat(interceptorIgnore).isNotNull();
        assertEquals("true", interceptorIgnore.tenantLine());
    }
}
