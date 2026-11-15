package com.github.sparkzxl.oauth.administration.platform.infrastructure.job;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.DataProtectionBulkTaskProperties;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.protection.application.service.ProtectionBulkTaskExecutionService;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBulkTaskLease;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionBulkTaskStatus;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 数据保护批量治理任务轮询器。
 *
 * <p>短间隔非阻塞轮询持久化任务：用任务活动互斥键和状态 CAS 认领可恢复任务，认领失败立即结束本轮，
 * 不等待分布式锁，也不占用调度线程重试。任务执行必须在任务所属租户上下文中进行，因此每轮先绑定
 * {@code scope_id} 再交给 adapter 执行端口处理；异常时保留租约到期事实，由可用实例通过条件更新接管。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Slf4j
public class DataProtectionBulkTaskPoller {

    private final ProtectionBulkTaskExecutionService executionService;
    private final DataProtectionBulkTaskProperties properties;
    private final RequestContextScope requestContextScope;
    private final String ownerInstance;

    /**
     * 创建批量治理任务轮询器。
     *
     * @param executionService    adapter 任务执行端口
     * @param properties          调度配置
     * @param requestContextScope 租户上下文写入端口
     */
    public DataProtectionBulkTaskPoller(ProtectionBulkTaskExecutionService executionService,
                                        DataProtectionBulkTaskProperties properties,
                                        RequestContextScope requestContextScope) {
        this.executionService = executionService;
        this.properties = properties;
        this.requestContextScope = requestContextScope;
        this.ownerInstance = resolveOwnerInstance();
    }

    /**
     * 轮询并执行可恢复的数据保护批量任务。
     */
    @Scheduled(fixedDelay = 5000, initialDelay = 30000)
    public void pollRecoverableTasks() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            for (int index = 0; index < properties.getMaxTasksPerPoll(); index++) {
                ProtectionBulkTaskLease lease = executionService.claimNext(ownerInstance);
                if (lease == null) {
                    return;
                }
                execute(lease);
            }
        } catch (RuntimeException exception) {
            log.error("数据保护批量任务轮询异常：instance={}, reason={}",
                    ownerInstance, exception.getMessage(), exception);
        }
    }

    private void execute(ProtectionBulkTaskLease lease) {
        try {
            ProtectionBulkTaskStatus status = requestContextScope.runAsTenant(lease.getScopeId(),
                    () -> executionService.executeClaimed(lease));
            log.info("数据保护批量任务本轮结束：taskId={}, status={}, instance={}",
                    lease.getTaskId(), status, ownerInstance);
        } catch (RuntimeException exception) {
            // 不吞掉任务事实：租约到期后由可用实例从任务字段游标继续。
            log.error("数据保护批量任务执行异常，等待租约到期接管：taskId={}, reason={}",
                    lease.getTaskId(), exception.getMessage(), exception);
        }
    }

    private static String resolveOwnerInstance() {
        try {
            String host = InetAddress.getLocalHost().getHostName();
            if (StringUtils.isNotBlank(host)) {
                return host + '-' + UUID.randomUUID();
            }
        } catch (UnknownHostException ignored) {
            log.warn("无法解析本机主机名，使用随机实例标识");
        }
        return "iam-server-" + UUID.randomUUID();
    }
}
