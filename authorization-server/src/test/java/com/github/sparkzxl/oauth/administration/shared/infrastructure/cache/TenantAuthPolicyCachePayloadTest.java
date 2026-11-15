package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.cache.serializer.RedisObjectSerializer;
import java.lang.reflect.Modifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 租户登录页策略相关缓存载荷的序列化契约测试。
 *
 * <p>背景（2026-09-21 线上实测）：框架缓存用 {@code RedisObjectSerializer}，其
 * {@code DefaultTyping.NON_FINAL + WRAPPER_ARRAY} 只给非 final 类型加最外层类型包装。此前把
 * {@code TenantAuthPolicyProjection}（final 复合对象）放进缓存，写入成功但读回抛
 * {@code MismatchedInputException: need JSON Array to contain As.WRAPPER_ARRAY type information}，
 * 导致所有登录相关端点 500。修复方式是只缓存普通实体行。</p>
 *
 * <p>本测试在两个层面钉住该约束：① 缓存行必须是非 final（否则序列化器不加类型包装）；
 * ② 缓存行经过真实序列化器必须能原样读回。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
class TenantAuthPolicyCachePayloadTest {

    private final RedisObjectSerializer serializer = new RedisObjectSerializer();

    @Test
    void cachedRowsMustBeNonFinalSoTypeInformationIsWritten() {
        assertThat(Modifier.isFinal(TenantInfo.class.getModifiers()))
                .as("TenantInfo 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
        assertThat(Modifier.isFinal(TenantLoginPolicy.class.getModifiers()))
                .as("TenantLoginPolicy 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
    }

    @Test
    void tenantInfoRoundTripsThroughRedisObjectSerializer() {
        TenantInfo tenant = new TenantInfo().setId(1L).setTenantId("master").setName("管理员租户").setStatus(true);

        Object restored = serializer.deserialize(serializer.serialize(tenant));

        assertThat(restored).isInstanceOf(TenantInfo.class);
        assertThat(((TenantInfo) restored).getTenantId()).isEqualTo("master");
        assertThat(((TenantInfo) restored).getName()).isEqualTo("管理员租户");
        assertThat(((TenantInfo) restored).getStatus()).isTrue();
    }

    @Test
    void tenantLoginPolicyRoundTripsThroughRedisObjectSerializer() {
        TenantLoginPolicy policy = new TenantLoginPolicy()
                .setTenantId("master")
                .setStatus(true)
                .setAllowedLoginMethods("password,passkey")
                .setRememberMeEnabled(true)
                .setRememberMeMaxAgeSeconds(3600);

        Object restored = serializer.deserialize(serializer.serialize(policy));

        assertThat(restored).isInstanceOf(TenantLoginPolicy.class);
        assertThat(((TenantLoginPolicy) restored).getTenantId()).isEqualTo("master");
        assertThat(((TenantLoginPolicy) restored).getAllowedLoginMethods()).isEqualTo("password,passkey");
        assertThat(((TenantLoginPolicy) restored).getRememberMeMaxAgeSeconds()).isEqualTo(3600);
    }
}
