package org.apollo.oauth.administration.application.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientSecretRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientSecret;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApplicationClientSecretMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用客户端密钥轮换配置 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Repository
public class ApplicationClientSecretRepositoryImpl extends ServiceImpl<ApplicationClientSecretMapper, ApplicationClientSecret> implements ApplicationClientSecretRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientSecret> listByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ApplicationClientSecret>()
                .eq(ApplicationClientSecret::getAppId, appId)
                .orderByDesc(ApplicationClientSecret::getIssuedAt));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientSecret> listUsableByAppIdForProtocol(String appId, java.time.LocalDateTime now) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return baseMapper.listUsableByAppIdForProtocol(appId, now);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean retireActiveByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return false;
        }
        return update(new ApplicationClientSecret().setStatus("RETIRING"),
                new LambdaUpdateWrapper<ApplicationClientSecret>()
                        .eq(ApplicationClientSecret::getAppId, appId)
                        .eq(ApplicationClientSecret::getStatus, "ACTIVE"));
    }
}
