package org.apollo.oauth.protection.migration.manualcorrection.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.List;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepository;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.migration.manualcorrection.mapper.HistoricalProtectedFieldManualCorrectionMapper;
import org.springframework.stereotype.Repository;

/**
 * 历史迁移人工修正清单的持久化实现。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Repository
@InterceptorIgnore(tenantLine = "true")
public class HistoricalProtectedFieldManualCorrectionRepositoryImpl
        extends ServiceImpl<HistoricalProtectedFieldManualCorrectionMapper, HistoricalProtectedFieldManualCorrection>
        implements HistoricalProtectedFieldManualCorrectionRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public void record(HistoricalProtectedFieldManualCorrection correction) {
        HistoricalProtectedFieldManualCorrection existing = getOne(
                new LambdaQueryWrapper<HistoricalProtectedFieldManualCorrection>()
                        .eq(HistoricalProtectedFieldManualCorrection::getTenantId, correction.getTenantId())
                        .eq(HistoricalProtectedFieldManualCorrection::getFieldCode, correction.getFieldCode())
                        .eq(HistoricalProtectedFieldManualCorrection::getRecordId, correction.getRecordId()));
        if (existing != null) {
            return;
        }
        if (!save(correction)) {
            throw new IllegalStateException("historical migration manual correction was rejected");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<HistoricalProtectedFieldManualCorrection> listPending() {
        return baseMapper.selectPendingWithOwnerName();
    }
}
