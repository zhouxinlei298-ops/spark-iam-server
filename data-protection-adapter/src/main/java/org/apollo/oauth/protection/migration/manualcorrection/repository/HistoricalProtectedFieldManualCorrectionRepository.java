package org.apollo.oauth.protection.migration.manualcorrection.repository;

import java.util.List;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;

/**
 * 历史受保护字段迁移人工修正清单仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
public interface HistoricalProtectedFieldManualCorrectionRepository {

    /**
     * 记录一项需要人工修正的迁移结果。
     *
     * @param correction 不含敏感值的修正定位信息
     */
    void record(HistoricalProtectedFieldManualCorrection correction);

    /**
     * 查询所有待人工修正记录，用于受限运维下载。
     *
     * @return 待人工修正清单
     */
    List<HistoricalProtectedFieldManualCorrection> listPending();
}
