package com.github.sparkzxl.oauth.iam.authorization.infrastructure.par;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.iam.redis.par.RedisPushedAuthorizationRequestStore;
import com.github.sparkzxl.iam.server.par.PushedAuthorizationRequestStore;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * PAR 存储接线测试：默认关闭、开启需要 Redis、缺少 Redis 时 fail-closed。
 */
class PushedAuthorizationRequestStoreConfigurationTest {

    @Test
    void doesNotRegisterStoreWhenParIsDisabled() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(PushedAuthorizationRequestStore.class);
        });
    }

    @Test
    void registersRedisStoreWhenParIsEnabled() {
        runner()
                .withPropertyValues("spark-iam.authorization-server.par.enabled=true")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(PushedAuthorizationRequestStore.class);
                    assertThat(context.getBean(PushedAuthorizationRequestStore.class))
                            .isInstanceOf(RedisPushedAuthorizationRequestStore.class);
                });
    }

    @Test
    void failsFastWhenParIsEnabledWithoutRedis() {
        new ApplicationContextRunner()
                .withUserConfiguration(PushedAuthorizationRequestStoreConfiguration.class)
                .withPropertyValues("spark-iam.enabled=true",
                        "spark-iam.authorization-server.par.enabled=true")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage(
                                    "PAR requires Redis: spark-iam.authorization-server.par.enabled=true "
                                            + "but no RedisOps bean is available; multi-instance deployments must "
                                            + "not fall back to in-memory pushed authorization storage. "
                                            + "Provide Redis or disable PAR.");
                });
    }

    private ApplicationContextRunner runner() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        RedisOps redisOps = mock(RedisOps.class);
        when(redisOps.getStringRedisTemplate()).thenReturn(redisTemplate);
        return new ApplicationContextRunner()
                .withUserConfiguration(PushedAuthorizationRequestStoreConfiguration.class)
                .withPropertyValues("spark-iam.enabled=true")
                .withBean(RedisOps.class, () -> redisOps);
    }
}
