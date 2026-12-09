package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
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
    public boolean retireActiveByAppId(String appId, java.time.LocalDateTime graceDeadline) {
        if (appId == null || appId.trim().isEmpty() || graceDeadline == null) {
            return false;
        }
        // 051 M3：RETIRING 行必有过期时间（max(原值, 宽限截止)），消除 NULL 永生行。
        return baseMapper.retireActiveWithGracePeriod(appId, graceDeadline) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean restoreRetiringByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return false;
        }
        // 轮换回滚（2026-12-08 演练实证缺口）：仅恢复宽限期内（expires_at 晚于当前时间）的 RETIRING 行；
        // 宽限已过的行恢复无意义，协议侧 listUsableByAppIdForProtocol 本就会按到期时间过滤。
        // 原 expires_at 为 NULL（永不过期）的密钥，宽限截止值会保留为其到期时间——需要「完全恢复原状」时可再轮换一次。
        return update(new LambdaUpdateWrapper<ApplicationClientSecret>()
                .eq(ApplicationClientSecret::getAppId, appId)
                .eq(ApplicationClientSecret::getStatus, "RETIRING")
                .gt(ApplicationClientSecret::getExpiresAt, java.time.LocalDateTime.now())
                .set(ApplicationClientSecret::getStatus, "ACTIVE"));
    }
}
