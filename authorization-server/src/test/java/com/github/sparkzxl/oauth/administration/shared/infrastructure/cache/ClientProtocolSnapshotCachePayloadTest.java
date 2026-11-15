package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.cache.serializer.RedisObjectSerializer;
import com.github.sparkzxl.cache.service.CacheService;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.support.CacheServiceTestSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 协议客户端快照行缓存载荷的序列化契约测试。
 *
 * <p>与 {@code TenantAuthPolicyProjection} 事故同源：框架 {@code RedisObjectSerializer} 采用
 * {@code DefaultTyping.NON_FINAL + WRAPPER_ARRAY}，只给非 final 类型加最外层类型包装。
 * 客户端行与策略行必须保持非 final，且必须能经真实序列化器原样读回，否则会在登录链路上
 * 直接抛出 {@code MismatchedInputException}。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
class ClientProtocolSnapshotCachePayloadTest {

    private final RedisObjectSerializer serializer = new RedisObjectSerializer();

    @Test
    void cachedRowsMustBeNonFinalSoTypeInformationIsWritten() {
        assertThat(Modifier.isFinal(ApplicationClient.class.getModifiers()))
                .as("ApplicationClient 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
        assertThat(Modifier.isFinal(ApplicationClientPolicy.class.getModifiers()))
                .as("ApplicationClientPolicy 必须是非 final，否则 RedisObjectSerializer 不会写入类型包装")
                .isFalse();
    }

    @Test
    void applicationClientRoundTripsThroughRedisObjectSerializer() {
        ApplicationClient client = new ApplicationClient()
                .setId(1L)
                .setAppId("master")
                .setTenantId("master")
                .setAvailable(true)
                .setRedirectUri("https://app.example.com/callback")
                .setGrantTypes("authorization_code")
                .setEnablePkce(true);

        Object restored = serializer.deserialize(serializer.serialize(client));

        assertThat(restored).isInstanceOf(ApplicationClient.class);
        assertThat(((ApplicationClient) restored).getAppId()).isEqualTo("master");
        assertThat(((ApplicationClient) restored).getAvailable()).isTrue();
        assertThat(((ApplicationClient) restored).getRedirectUri())
                .isEqualTo("https://app.example.com/callback");
    }

    @Test
    void applicationClientPolicyRoundTripsThroughRedisObjectSerializer() {
        ApplicationClientPolicy policy = new ApplicationClientPolicy()
                .setId(2L)
                .setAppId("master")
                .setTenantId("master")
                .setTokenEndpointAuthMethod("client_secret_post")
                .setMinimumAcrValue("urn:spark-iam:acr:mfa")
                .setJwks("{\"keys\":[]}");

        Object restored = serializer.deserialize(serializer.serialize(policy));

        assertThat(restored).isInstanceOf(ApplicationClientPolicy.class);
        assertThat(((ApplicationClientPolicy) restored).getAppId()).isEqualTo("master");
        assertThat(((ApplicationClientPolicy) restored).getTokenEndpointAuthMethod())
                .isEqualTo("client_secret_post");
        assertThat(((ApplicationClientPolicy) restored).getMinimumAcrValue())
                .isEqualTo("urn:spark-iam:acr:mfa");
    }

    @Test
    void enabledCacheServesSecondReadWithoutReloading() {
        CacheService cacheService = CacheServiceTestSupport.inMemory();
        ClientProtocolSnapshotCache cache = new ClientProtocolSnapshotCache(cacheService, 60L);
        AtomicInteger loads = new AtomicInteger();

        cache.read(AuthCacheKey.applicationClientProtocolKey("master"), () -> {
            loads.incrementAndGet();
            return new ApplicationClient().setAppId("master");
        });
        cache.read(AuthCacheKey.applicationClientProtocolKey("master"), () -> {
            loads.incrementAndGet();
            return new ApplicationClient().setAppId("master");
        });

        assertThat(cache.enabled()).isTrue();
        assertThat(loads).hasValue(1);
    }

    @Test
    void disabledCacheNeverStores() {
        CacheService cacheService = CacheServiceTestSupport.inMemory();
        ClientProtocolSnapshotCache cache = new ClientProtocolSnapshotCache(cacheService, 0L);
        AtomicInteger loads = new AtomicInteger();

        for (int round = 0; round < 2; round++) {
            cache.read(AuthCacheKey.applicationClientProtocolKey("master"), () -> {
                loads.incrementAndGet();
                return new ApplicationClient().setAppId("master");
            });
        }

        assertThat(cache.enabled()).isFalse();
        assertThat(loads).hasValue(2);
    }
}
