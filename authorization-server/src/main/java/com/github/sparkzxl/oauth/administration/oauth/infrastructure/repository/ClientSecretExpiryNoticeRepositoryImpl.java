package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ClientSecretExpiryNoticeRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ClientSecretExpiryNoticeMapper;

/**
 * <p>
 * 客户端密钥到期提醒台账 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
@Repository
public class ClientSecretExpiryNoticeRepositoryImpl
        extends ServiceImpl<ClientSecretExpiryNoticeMapper, ClientSecretExpiryNotice>
        implements ClientSecretExpiryNoticeRepository {

    /**
     * {@inheritDoc}
     *
     * <p>唯一键冲突即视为「已有同键记录」：并发占位或重复扫描都安全退化为 false，
     * 不抛出异常打断扫描。</p>
     */
    @Override
    public boolean tryInsertPending(ClientSecretExpiryNotice notice) {
        if (notice == null || notice.getSecretId() == null || notice.getThresholdDays() == null
                || notice.getExpirySnapshot() == null) {
            return false;
        }
        try {
            return save(notice);
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasSentNotice(Long secretId, Integer thresholdDays, LocalDateTime expirySnapshot) {
        if (secretId == null || thresholdDays == null || expirySnapshot == null) {
            return false;
        }
        return count(new LambdaQueryWrapper<ClientSecretExpiryNotice>()
                .eq(ClientSecretExpiryNotice::getSecretId, secretId)
                .eq(ClientSecretExpiryNotice::getThresholdDays, thresholdDays)
                .eq(ClientSecretExpiryNotice::getExpirySnapshot, expirySnapshot)
                .eq(ClientSecretExpiryNotice::getStatus, ClientSecretExpiryNotice.STATUS_SENT)) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ClientSecretExpiryNotice getBySecretAndThreshold(Long secretId, Integer thresholdDays,
                                                            LocalDateTime expirySnapshot) {
        if (secretId == null || thresholdDays == null || expirySnapshot == null) {
            return null;
        }
        return getOne(new LambdaQueryWrapper<ClientSecretExpiryNotice>()
                .eq(ClientSecretExpiryNotice::getSecretId, secretId)
                .eq(ClientSecretExpiryNotice::getThresholdDays, thresholdDays)
                .eq(ClientSecretExpiryNotice::getExpirySnapshot, expirySnapshot), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean markSent(Long id, LocalDateTime notifiedAt, LocalDateTime now) {
        if (id == null) {
            return false;
        }
        return baseMapper.markSent(id, notifiedAt, now) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean markFailed(Long id, LocalDateTime now) {
        if (id == null) {
            return false;
        }
        return baseMapper.markFailed(id, now) > 0;
    }
}
