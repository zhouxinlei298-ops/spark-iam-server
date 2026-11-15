package com.github.sparkzxl.oauth.administration.principal.infrastructure.job;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.RejectedExecutionException;
import javax.annotation.PreDestroy;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.stereotype.Component;

/**
 * 系统跨租户维护轮询器，单个专用 worker 串行扫描及撤销，无排队、无请求租户上下文。
 * 固定延迟触发仅投递；阻塞的真实适配不会占用共享 scheduler，也不会产生后续任务堆积。
 * 不取消运行线程来推断副作用停止；实例退出或故障后的恢复仍由数据库租约保护。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Component
public class PublicPasswordResetRevocationPoller implements SchedulingConfigurer {
    private static final Logger LOG = LoggerFactory.getLogger(PublicPasswordResetRevocationPoller.class);
    private final PublicPasswordResetRevocationDispatcher dispatcher;
    private final PublicPasswordResetRevocationMapper mapper;
    private final Clock clock;
    private final int batchSize;
    private final int delayMillis;
    private final ThreadPoolExecutor worker;
    // 仅专用 worker 访问；完整键游标轮转避免坏记录或其他实例的冷却登记饿死后续项。
    private String afterTenant = "";
    private String afterFlow = "";

    /**
     * 固定有界策略并创建惰性启动的单 worker；默认关闭时不创建线程或访问存储。
     *
     * @param dispatcher 负责准入与实际撤销的执行器
     * @param mapper 系统维护专用最小键扫描 Mapper
     * @param properties 集中绑定并校验的扫描配置
     * @param clock 命名 UTC 时钟
     */
    public PublicPasswordResetRevocationPoller(PublicPasswordResetRevocationDispatcher dispatcher,
            PublicPasswordResetRevocationMapper mapper, PublicPasswordResetRevocationProperties properties,
            @Qualifier("publicPasswordResetRevocationClock") Clock clock) {
        properties.validate();
        this.dispatcher = dispatcher;
        this.mapper = mapper;
        this.clock = clock;
        batchSize = properties.getBatchSize();
        delayMillis = properties.getPollDelayMillis();
        worker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new SynchronousQueue<>(), task -> {
            Thread thread = new Thread(task, "public-reset-revocation");
            thread.setDaemon(true);
            return thread;
        }, new ThreadPoolExecutor.AbortPolicy());
    }

    /**
     * 接入宿主已有调度能力，不额外全局启用调度。
     *
     * @param registrar 宿主调度注册器
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(new IntervalTask(this::poll, delayMillis, delayMillis));
    }

    /**
     * 非阻塞触发；忙碌、关闭或未就绪时不排队、不扫描、不消耗尝试次数。
     */
    public void poll() {
        if (!dispatcher.available()) {
            return;
        }
        try {
            worker.execute(this::runBatch);
        } catch (RejectedExecutionException busyOrStopped) {
            // 忙碌或关闭后丢弃本次唤醒，后续固定延迟再尝试。
        }
    }

    private void runBatch() {
        try {
            if (!dispatcher.available()) {
                return;
            }
            List<PublicPasswordResetRevocation> rows = mapper.scanDue(clock.millis(), afterTenant, afterFlow, batchSize);
            if (rows.isEmpty()) {
                afterTenant = "";
                afterFlow = "";
                return;
            }
            for (PublicPasswordResetRevocation row : rows) {
                afterTenant = row.getTenantId();
                afterFlow = row.getFlowId();
                try {
                    dispatcher.dispatch(afterTenant, afterFlow);
                } catch (RuntimeException failure) {
                    LOG.warn("Password reset revocation item failed; persistent state retained");
                }
            }
        } catch (RuntimeException failure) {
            LOG.warn("Password reset revocation scan failed; retry on next poll");
        }
    }

    /**
     * 停止接受新任务，允许已开始的调用返回；不退还次数或取消线程宣称副作用停止。
     */
    @PreDestroy
    public void close() {
        worker.shutdown();
    }
}
