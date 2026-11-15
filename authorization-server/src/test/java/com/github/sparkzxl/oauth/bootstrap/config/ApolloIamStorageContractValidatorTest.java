package com.github.sparkzxl.oauth.bootstrap.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.mock.env.MockEnvironment;

class ApolloIamStorageContractValidatorTest {

    @Test
    void productionRequiresRedisForAuthorizationAndSso() throws Exception {
        MockEnvironment environment = productionEnvironment()
                .withProperty("spark-iam.authorization-server.storage-mode", "in-memory")
                .withProperty("spark-iam.sso.storage-mode", "redis");
        ObjectProvider<RedisConnectionFactory> provider = redisProvider();

        assertThatThrownBy(() -> new ApolloIamStorageContractValidator(environment, provider)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("authorization-server.storage-mode");
    }

    @Test
    void productionRejectsUnknownStorageModeUsingFrameworkVocabulary() {
        MockEnvironment environment = productionEnvironment()
                .withProperty("spark-iam.authorization-server.storage-mode", "database");
        ObjectProvider<RedisConnectionFactory> provider = redisProvider();

        assertThatThrownBy(() -> new ApolloIamStorageContractValidator(environment, provider)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("unsupported storage mode");
    }

    @Test
    void productionRejectsBlankStorageModeInsteadOfFallingBackToMemory() {
        MockEnvironment environment = productionEnvironment()
                .withProperty("spark-iam.authorization-server.storage-mode", "  ");
        ObjectProvider<RedisConnectionFactory> provider = redisProvider();

        assertThatThrownBy(() -> new ApolloIamStorageContractValidator(environment, provider)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("authorization-server.storage-mode");
    }

    @Test
    void productionAcceptsUppercaseRedisMode() throws Exception {
        MockEnvironment environment = productionEnvironment()
                .withProperty("spark-iam.authorization-server.storage-mode", "REDIS");
        ObjectProvider<RedisConnectionFactory> provider = redisProvider();

        new ApolloIamStorageContractValidator(environment, provider).afterPropertiesSet();
    }

    @Test
    void productionRequiresRedisConnectionFactory() {
        MockEnvironment environment = productionEnvironment();
        ObjectProvider<RedisConnectionFactory> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        assertThatThrownBy(() -> new ApolloIamStorageContractValidator(environment, provider)
                .afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RedisConnectionFactory");
    }

    @Test
    void nonProductionKeepsLocalInMemoryDefaultsAvailable() throws Exception {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spark-iam.authorization-server.production-mode", "false");
        new ApolloIamStorageContractValidator(environment, mock(ObjectProvider.class))
                .afterPropertiesSet();
    }

    private static MockEnvironment productionEnvironment() {
        return new MockEnvironment()
                .withProperty("spark-iam.authorization-server.production-mode", "true")
                .withProperty("spark-iam.authorization-server.storage-mode", "redis")
                .withProperty("spark-iam.sso.storage-mode", "redis")
                .withProperty("spark-iam.redis.key-prefix", "spark-iam:test:");
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<RedisConnectionFactory> redisProvider() {
        ObjectProvider<RedisConnectionFactory> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mock(RedisConnectionFactory.class));
        return provider;
    }
}
