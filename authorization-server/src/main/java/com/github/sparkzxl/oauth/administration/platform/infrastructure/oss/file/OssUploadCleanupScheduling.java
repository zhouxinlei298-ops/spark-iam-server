package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import org.springframework.context.annotation.Conditional;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.stereotype.Component;

/**
 * 签名到期后清理暂存对象；版本CAS防止与完成登记互相覆盖。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage
 * @since 2026-10-07
 */
@Component
@RequiredArgsConstructor
@Conditional(ApolloOssProperties.RuntimeEnabled.class)
public class OssUploadCleanupScheduling implements SchedulingConfigurer {

    private final ManagedOssFileStorage storage;

    private final ApolloOssProperties properties;

    /**
     * 按集中配置注册固定间隔清理任务。
     *
     * @param registrar registrar参数
     */
    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(
                new IntervalTask(
                        this::cleanup,
                        properties.getUploadCleanup().getIntervalMs(),
                        0));
    }

    /**
     * 触发到期上传会话清理，目标来自持久化记录。
     */
    public void cleanup() {
        storage.cleanupExpired();
    }
}
