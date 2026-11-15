package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config;

import java.time.Clock;
import java.util.UUID;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketCheckQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketInspection;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket.OssBucketCheckWorker;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * 显式启用桶操作调度；默认关闭，环境执行前核对已提交任务范围。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Conditional(ApolloOssProperties.BucketCheckEnabled.class)
public class OssBucketCheckSchedulingConfiguration {

    /**
     * 装配桶检查任务执行器。
     *
     * @param queue      提供持久化任务与防护令牌的队列
     * @param inspection 当前供应商的桶能力检查适配器
     * @return 固定配置版本的桶检查执行器
     */
    @Bean
    public OssBucketCheckWorker ossBucketCheckWorker(
            OssBucketCheckQueue queue, OssBucketInspection inspection) {
        return new OssBucketCheckWorker(
                queue, inspection, Clock.systemUTC(), UUID.randomUUID().toString());
    }

    /**
     * 装配桶检查任务轮询器。
     *
     * @param worker     执行已领取发布或检查任务的工作器
     * @param properties properties参数
     * @return 桶检查任务轮询器
     */
    @Bean
    public SchedulingConfigurer ossBucketCheckPoller(
            OssBucketCheckWorker worker, ApolloOssProperties properties) {
        return new Poller(worker, properties);
    }

    /**
     * 单个实例串行执行已提交任务；多实例由数据库租约协调。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public static final class Poller implements SchedulingConfigurer {

        private final OssBucketCheckWorker worker;

        private final long intervalMs;

        /**
         * 装配单实例串行执行的桶检查轮询器。
         *
         * @param worker     桶检查任务执行器
         * @param properties Apollo OSS完整配置
         */
        public Poller(OssBucketCheckWorker worker, ApolloOssProperties properties) {
            this.worker = worker;
            this.intervalMs = properties.getBucketCheck().getPollIntervalMs();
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
            worker.runOnce();
        }
    }
}
