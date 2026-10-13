package org.apollo.oauth.administration.protection.application.port;

import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationBatchResult;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * <p>
 * 历史受保护字段迁移适配器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
public interface HistoricalProtectedFieldMigrationAdapter {

    /**
     * 判断是否支持保护描述符
     *
     * @param descriptor 保护字段描述符
     * @return 是否支持迁移
     */
    boolean supports(ProtectionDescriptor descriptor);

    /**
     * 迁移一个受限批次
     *
     * @param descriptor 保护字段描述符
     * @param decryptor  历史值解密器
     * @param batchSize  单批处理数量
     * @return 迁移批次结果
     */
    HistoricalProtectedFieldMigrationBatchResult migrateOneBatch(ProtectionDescriptor descriptor,
                                                                 LegacyProtectedValueDecryptor decryptor,
                                                                 int batchSize);
}
