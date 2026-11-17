package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Apollo部署侧OSS完整配置；本地凭据路径不接受发布文档覆盖。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "spark.iam.oss")
public class ApolloOssProperties {

    /**
     * 是否启用已发布配置消费。
     */
    @NestedConfigurationProperty
    private final Runtime runtime = new Runtime();

    /**
     * 是否启用桶操作任务调度。
     */
    @NestedConfigurationProperty
    private final BucketCheck bucketCheck = new BucketCheck();

    /**
     * 是否启用发布任务调度。
     */
    @NestedConfigurationProperty
    private final Publication publication = new Publication();

    /**
     * 是否启用上传过期对象清理。
     */
    @NestedConfigurationProperty
    private final UploadCleanup uploadCleanup = new UploadCleanup();

    /**
     * 判断OSS运行时是否显式开启。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static class RuntimeEnabled implements Condition {

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata annotated) {
            return enabled(context, Runtime.PROPERTY_PREFIX);
        }
    }

    /**
     * 判断桶检查调度是否显式开启。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static class BucketCheckEnabled implements Condition {

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata annotated) {
            return enabled(context, BucketCheck.PROPERTY_PREFIX);
        }
    }

    /**
     * 判断发布调度是否显式开启。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    public static class PublicationEnabled implements Condition {

        /**
         * {@inheritDoc}
         */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata annotated) {
            return enabled(context, Publication.PROPERTY_PREFIX);
        }
    }

    private static boolean enabled(ConditionContext context, String prefix) {
        Environment environment = context.getEnvironment();
        return Binder.get(environment)
                .bind(prefix + ".enabled", Bindable.of(Boolean.class))
                .orElse(false);
    }

    /**
     * 固定部署侧OSS运行配置；路径和环境变量优先于远端文档。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Getter
    @Setter
    public static class Runtime {

        /**
         * 配置绑定前缀。
         */
        public static final String PROPERTY_PREFIX = "spark.iam.oss.runtime";

        /**
         * 是否启用已发布配置消费；部署切换前保持关闭。
         */
        private boolean enabled;

        /**
         * 消费环境编码，必须与完整快照一致。
         */
        private String environment;

        /**
         * 专属OSS配置Nacos地址；未设置时沿用当前服务配置。
         */
        private String serverAddress;

        /**
         * Nacos命名空间ID；空串为public，未设置时沿用当前服务配置。
         */
        private String namespace;

        /**
         * Nacos分组；未设置时沿用当前服务配置。
         */
        private String group;

        /**
         * 业务侧固定订阅DataId；由部署配置定义，不由快照覆盖。
         */
        private String dataId = "spark-oss-config.yaml";

    }

    /**
     * 桶检查任务配置；显式开启后才提交或执行远端检查。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Getter
    @Setter
    public static class BucketCheck {

        /**
         * 配置绑定前缀。
         */
        public static final String PROPERTY_PREFIX = "spark.iam.oss.bucket-check";

        /**
         * 是否启用桶检查调度。
         */
        private boolean enabled;

        /**
         * 上次执行完成到下次执行的等待毫秒数。
         */
        private long pollIntervalMs = 5000;
    }

    /**
     * 服务级发布任务配置；独立于Center自身OSS消费开关。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Getter
    @Setter
    public static class Publication {

        /**
         * 配置绑定前缀。
         */
        public static final String PROPERTY_PREFIX = "spark.iam.oss.publication";

        /**
         * 是否启用发布任务调度。
         */
        private boolean enabled;

        /**
         * 专属OSS配置Nacos地址；未设置时沿用当前服务配置。
         */
        private String serverAddress;

        /**
         * 上次执行完成到下次执行的等待毫秒数。
         */
        private long pollIntervalMs = 5000;

        /**
         * 部署侧允许发布到的命名空间；空时仅允许当前目标。
         */
        private List<String> allowedNamespaces;

        /**
         * 部署侧允许发布到的分组；空时仅允许当前目标。
         */
        private List<String> allowedGroups;

    }

    /**
     * 上传过期对象清理配置。
     *
     * @author zhouxinlei
     * @since 2026-10-08
     */
    @Getter
    @Setter
    public static class UploadCleanup {

        /**
         * 配置绑定前缀。
         */
        public static final String PROPERTY_PREFIX = "spark.iam.oss.upload-cleanup";

        /**
         * 上次清理完成到下次清理的等待毫秒数。
         */
        private long intervalMs = 60000;
    }

}
