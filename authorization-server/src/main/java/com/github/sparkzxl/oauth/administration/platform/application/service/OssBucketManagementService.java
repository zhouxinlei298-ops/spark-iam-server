package com.github.sparkzxl.oauth.administration.platform.application.service;

import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckStatus;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketCheckQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckOperationEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 桶检查及创建的受控命令入口；先鉴权再检查固定配置和期望版本。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Service
@RequiredArgsConstructor
public class OssBucketManagementService {

    private final OssPlatformManagementAccess access;

    private final OssManagementRepository configurations;

    private final OssBucketCheckQueue checks;

    /**
     * 校验管理权限并登记固定配置版本的桶操作任务。
     *
     * @param configId         全局存储配置主键
     * @param expectedRevision 调用方确认过的配置版本，变更时拒绝执行
     * @param operationType    桶检查或创建操作编码
     * @return 待执行桶操作的任务状态
     */
    @Transactional(rollbackFor = Exception.class)
    public OssBucketCheckStatus request(
            long configId, long expectedRevision, String operationType) {
        String actor = access.requiredActor();
        OssStorageCheckOperationEnum.fromCode(operationType);
        OssStorageDefinition configuration = configurations.claimVersion(configId);
        if (configuration == null || configuration.getRevision() != expectedRevision) {
            throw new IllegalArgumentException("配置不存在或版本已经变化");
        }
        if (OssStorageCheckOperationEnum.CREATE_BUCKET.getCode().equals(operationType)
                && (!configuration.isWriteEnabled() || configuration.isRetired())) {
            throw new IllegalArgumentException("已停止新写的配置不能创建桶");
        }
        return checks.enqueue(configuration, operationType, actor);
    }

    /**
     * 读取当前配置的最近检查任务及其版本有效性。
     *
     * @param configId 全局存储配置主键
     * @return 最近的配置检查任务，尚无任务时返回null
     */
    public OssBucketCheckStatus latest(long configId) {
        access.requiredActor();
        return checks.latest(configId);
    }
}
