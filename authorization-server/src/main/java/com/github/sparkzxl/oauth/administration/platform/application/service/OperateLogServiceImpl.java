package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.log.entity.OptRecordLog;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.convert.OperateLogConvert;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OperateLogVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OperateLogRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OperateLog;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Operate日志服务实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperateLogServiceImpl implements OperateLogService {

    private final OperateLogRepository operateLogRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<OperateLogVO> page(Page<OperateLog> page, OperateLogDTO query) {
        Page<OperateLog> result = operateLogRepository.page(page, wrapper(query));
        return OperateLogConvert.toVOPage(result);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OperateLogVO> list(OperateLogDTO query) {
        return OperateLogConvert.toVOList(operateLogRepository.list(wrapper(query).last(QueryLimiter.listLimitSql())));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OperateLogVO getById(Long id) {
        return OperateLogConvert.toVO(operateLogRepository.getById(id));
    }

    /**
     * 记录。
     *
     * @param record 记录参数
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void record(OptRecordLog record) {
        if (record == null || !StringUtils.hasText(record.getCategory())) {
            return;
        }
        if (!StringUtils.hasText(record.getTenantId())) {
            log.warn("忽略没有租户上下文的操作审计: category={}, requestUrl={}",
                    record.getCategory(), record.getRequestUrl());
            return;
        }
        operateLogRepository.save(OperateLogConvert.from(record));
    }

    private LambdaQueryWrapper<OperateLog> wrapper(OperateLogDTO query) {
        OperateLogDTO safeQuery = query == null ? new OperateLogDTO() : query;
        return new LambdaQueryWrapper<OperateLog>()
                .eq(StringUtils.hasText(safeQuery.getBizNo()), OperateLog::getBizNo, safeQuery.getBizNo())
                .eq(StringUtils.hasText(safeQuery.getCategory()), OperateLog::getCategory, safeQuery.getCategory())
                .eq(StringUtils.hasText(safeQuery.getOperatorId()), OperateLog::getOperatorId, safeQuery.getOperatorId())
                .like(StringUtils.hasText(safeQuery.getOperator()), OperateLog::getOperator, safeQuery.getOperator())
                .like(StringUtils.hasText(safeQuery.getRequestUrl()), OperateLog::getRequestUrl, safeQuery.getRequestUrl())
                .ge(safeQuery.getStartTime() != null, OperateLog::getStartTime, safeQuery.getStartTime())
                .le(safeQuery.getFinishTime() != null, OperateLog::getStartTime, safeQuery.getFinishTime())
                .orderByDesc(OperateLog::getStartTime)
                .orderByDesc(OperateLog::getId);
    }
}
