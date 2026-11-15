package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.ClientAuthAttemptRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.ClientAuthAttemptMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 认证尝试记录 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class ClientAuthAttemptRepositoryImpl extends ServiceImpl<ClientAuthAttemptMapper, ClientAuthAttempt> implements ClientAuthAttemptRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public void saveAuditAttempt(ClientAuthAttempt attempt) {
        if (attempt.getId() == null) {
            attempt.setId(IdWorker.getId());
        }
        baseMapper.insertAuditAttempt(attempt);
    }
}
