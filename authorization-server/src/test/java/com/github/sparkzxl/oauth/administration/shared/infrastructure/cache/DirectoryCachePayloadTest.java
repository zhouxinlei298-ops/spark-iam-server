package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.cache.serializer.RedisObjectSerializer;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 全局/租户目录缓存载荷的序列化契约测试。
 *
 * <p>与 {@code TenantAuthPolicyProjection} 事故同源：框架 {@code RedisObjectSerializer} 采用
 * {@code DefaultTyping.NON_FINAL + WRAPPER_ARRAY}，只给非 final 类型加最外层类型包装。
 * 目录行必须是非 final 实体，且 {@code ArrayList<实体>} 必须能原样读回，否则登录链路上会直接
 * 抛出 {@code MismatchedInputException}。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
class DirectoryCachePayloadTest {

    private final RedisObjectSerializer serializer = new RedisObjectSerializer();

    @Test
    void cachedRowsMustBeNonFinalSoTypeInformationIsWritten() {
        assertThat(Modifier.isFinal(OauthScope.class.getModifiers()))
                .as("OauthScope 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
        assertThat(Modifier.isFinal(TenantAuthPageProfile.class.getModifiers()))
                .as("TenantAuthPageProfile 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
    }

    @Test
    void scopeDirectoryListRoundTripsThroughRedisObjectSerializer() {
        ArrayList<OauthScope> directory = new ArrayList<>(Arrays.asList(
                new OauthScope().setScopeCode("openid").setScopeName("OpenID").setConsentRequired(true),
                new OauthScope().setScopeCode("profile").setScopeName("资料")));

        Object restored = serializer.deserialize(serializer.serialize(directory));

        assertThat(restored).isInstanceOf(ArrayList.class);
        ArrayList<?> rows = (ArrayList<?>) restored;
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).isInstanceOf(OauthScope.class);
        assertThat(((OauthScope) rows.get(0)).getScopeCode()).isEqualTo("openid");
        assertThat(((OauthScope) rows.get(1)).getScopeName()).isEqualTo("资料");
    }

    @Test
    void tenantAuthPageProfileRoundTripsThroughRedisObjectSerializer() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setTenantId("master")
                .setStatus("ENABLED")
                .setPublishedVersion(3);

        Object restored = serializer.deserialize(serializer.serialize(profile));

        assertThat(restored).isInstanceOf(TenantAuthPageProfile.class);
        assertThat(((TenantAuthPageProfile) restored).getTenantId()).isEqualTo("master");
        assertThat(((TenantAuthPageProfile) restored).getStatus()).isEqualTo("ENABLED");
        assertThat(((TenantAuthPageProfile) restored).getPublishedVersion()).isEqualTo(3);
    }
}
