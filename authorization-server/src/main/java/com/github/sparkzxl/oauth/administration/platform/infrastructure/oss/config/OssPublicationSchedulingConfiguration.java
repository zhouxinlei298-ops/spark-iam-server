package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.PropertyKeyConst;
import java.time.Clock;
import java.util.Properties;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationCatalog;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTransport;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.NacosOssPublicationRouter;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssPublicationWorker;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * 服务级目标独立轮询；发布治理不要求Center启用自身OSS消费。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Conditional(ApolloOssProperties.PublicationEnabled.class)
public class OssPublicationSchedulingConfiguration {

    /**
     * 装配按受控目标选择Nacos连接的发布传输器。
     *
     * @param manager       Nacos配置管理器，提供当前受控环境的连接信息
     * @param ossProperties Apollo部署侧OSS完整配置
     * @return 按受控目标选择连接的Nacos传输适配器
     */
    @Bean
    public NacosOssPublicationRouter ossPublicationTransport(
            NacosConfigManager manager, ApolloOssProperties ossProperties) {
        Properties nacosProperties = new Properties();
        nacosProperties.putAll(manager.getNacosConfigProperties().assembleConfigServiceProperties());
        String address = ossProperties.getPublication().getServerAddress();
        if (address != null) {
            nacosProperties.setProperty(PropertyKeyConst.SERVER_ADDR, address);
        }
        return new NacosOssPublicationRouter(nacosProperties);
    }

    /**
     * 装配发布任务轮询器。
     *
     * @param queue         提供持久化任务与防护令牌的队列
     * @param catalog       读取受控目标与显式挂载范围的目录端口
     * @param transport     执行受控目标读取和CAS发布的传输端口
     * @param ossProperties OSSProperties参数
     * @return 发布任务轮询器
     */
    @Bean
    public SchedulingConfigurer ossPublicationPoller(
            OssPublicationQueue queue,
            OssPublicationCatalog catalog,
            NacosOssPublicationRouter transport,
            ApolloOssProperties ossProperties) {
        return new PublicationPoller(queue, catalog, transport, ossProperties);
    }

    /**
     * 发布轮询器，远端Nacos请求在数据库事务外执行。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    @Slf4j
    public static final class PublicationPoller implements SchedulingConfigurer {

        private final OssPublicationQueue queue;

        private final OssPublicationCatalog catalog;

        private final OssPublicationTransport transport;

        private final String owner = UUID.randomUUID().toString();

        private final long intervalMs;

        /**
         * 装配发布任务轮询器，按受控目标调度发布。
         *
         * @param queue      持久化任务及租约队列
         * @param catalog    受控发布目标目录
         * @param transport  远端Nacos读写适配器
         * @param properties Apollo OSS完整配置
         */
        public PublicationPoller(
                OssPublicationQueue queue,
                OssPublicationCatalog catalog,
                NacosOssPublicationRouter transport,
                ApolloOssProperties properties) {
            this.queue = queue;
            this.catalog = catalog;
            this.transport = transport;
            this.intervalMs = properties.getPublication().getPollIntervalMs();
        }

        /**
         * 按集中配置注册固定间隔任务。
         *
         * @param registrar registrar参数
         */
        @Override
        public void configureTasks(ScheduledTaskRegistrar registrar) {
            registrar.addFixedDelayTask(new IntervalTask(this::poll, intervalMs, 0));
        }

        /**
         * 轮询当前可执行的后台任务。
         */
        public void poll() {
            for (OssPublicationTargetDefinition target : catalog.dispatchableTargets()) {
                try {
                    new OssPublicationWorker(queue, transport, target, Clock.systemUTC(), owner)
                            .runOnce();
                } catch (RuntimeException e) {
                    log.warn("OSS目标轮询失败，错误类型={}", e.getClass().getSimpleName());
                }
            }
        }
    }
}
