package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.storage.StorageMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

/**
 * <p>授权服务器共享存储启动契约校验。</p>
 *
 * <p>生产多实例部署不能静默退回进程内授权、SSO 或 Flow 会话存储；配置错误必须在启动期失败，
 * 避免节点之间产生互不可见的授权状态。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-11-02
 */
@Component
public final class ApolloIamStorageContractValidator implements InitializingBean {

    private final Environment environment;
    private final ObjectProvider<RedisConnectionFactory> redisConnectionFactories;

    public ApolloIamStorageContractValidator(Environment environment,
                                             ObjectProvider<RedisConnectionFactory> redisConnectionFactories) {
        this.environment = environment;
        this.redisConnectionFactories = redisConnectionFactories;
    }

    @Override
    public void afterPropertiesSet() {
        if (!environment.getProperty("spark-iam.authorization-server.production-mode", Boolean.class, false)) {
            return;
        }
        List<String> errors = new ArrayList<String>();
        requireRedis("spark-iam.authorization-server.storage-mode", errors);
        requireRedis("spark-iam.sso.storage-mode", errors);
        if (environment.getProperty("spark-iam.flow.enabled", Boolean.class, false)) {
            requireRedis("spark-iam.flow.session.storage-mode", errors);
        }
        String keyPrefix = environment.getProperty("spark-iam.redis.key-prefix");
        if (keyPrefix == null || keyPrefix.trim().isEmpty()) {
            errors.add("spark-iam.redis.key-prefix must be configured");
        }
        if (redisConnectionFactories.getIfAvailable() == null) {
            errors.add("RedisConnectionFactory bean is required in production mode");
        }
        if (!errors.isEmpty()) {
            throw new IllegalStateException("IAM storage contract validation failed: " + errors);
        }
    }

    /**
     * 使用框架统一的存储模式词汇校验生产共享存储选择。
     *
     * <p>空白或未知值按配置错误拒绝，不能静默回落进程内存；错误信息只包含属性名和模式值，
     * 不输出连接信息。</p>
     */
    private void requireRedis(String property, List<String> errors) {
        String value = environment.getProperty(property, "memory");
        StorageMode mode;
        try {
            mode = StorageMode.fromProperty(value);
        } catch (IllegalArgumentException unsupported) {
            errors.add(property + " has an unsupported storage mode: " + value);
            return;
        }
        if (mode != StorageMode.REDIS) {
            errors.add(property + " must be redis in production mode");
        }
    }
}
