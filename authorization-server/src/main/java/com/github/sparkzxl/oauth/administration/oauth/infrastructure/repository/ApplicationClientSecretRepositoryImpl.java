package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretLifetimeProperties;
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

    private final ClientSecretLifetimeProperties clientSecretLifetimeProperties;

    /**
     * 构造器。
     *
     * @param clientSecretLifetimeProperties 客户端密钥最长寿命配置
     */
    public ApplicationClientSecretRepositoryImpl(ClientSecretLifetimeProperties clientSecretLifetimeProperties) {
        this.clientSecretLifetimeProperties = clientSecretLifetimeProperties;
    }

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
        return baseMapper.listUsableByAppIdForProtocol(appId, now, now.minus(maxLifetime()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationClientSecret> listActiveForExpiryScan(java.time.LocalDateTime now) {
        return baseMapper.listActiveForExpiryScan(now.minus(maxLifetime()));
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
    public Set<String> listActiveHashesByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return Collections.emptySet();
        }
        return activeHashes(list(new LambdaQueryWrapper<ApplicationClientSecret>()
                .eq(ApplicationClientSecret::getAppId, appId)), LocalDateTime.now());
    }

    /**
     * {@inheritDoc}
     *
     * <p>去重并剔除空白标识后一次查齐；在内存里按应用分组并过滤出当前有效行。</p>
     */
    @Override
    public Map<String, Set<String>> mapActiveHashesByAppIds(Collection<String> appIds) {
        if (appIds == null || appIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<String> distinct = new LinkedHashSet<>();
        for (String appId : appIds) {
            if (appId != null && !appId.trim().isEmpty()) {
                distinct.add(appId);
            }
        }
        if (distinct.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ApplicationClientSecret> rows = list(new LambdaQueryWrapper<ApplicationClientSecret>()
                .in(ApplicationClientSecret::getAppId, distinct));
        Map<String, Set<String>> hashesByAppId = new HashMap<>();
        if (rows.isEmpty()) {
            return hashesByAppId;
        }
        LocalDateTime now = LocalDateTime.now();
        for (ApplicationClientSecret row : rows) {
            // 过滤与单应用版共用同一判定：ACTIVE 且未到期才代表「当前有效密钥」。
            if (isActiveAndUsable(row, now)) {
                hashesByAppId.computeIfAbsent(row.getAppId(), key -> new HashSet<>()).add(row.getSecretHash());
            }
        }
        return hashesByAppId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationClientSecret findLatestRetiringByAppId(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return null;
        }
        List<ApplicationClientSecret> candidates = list(new LambdaQueryWrapper<ApplicationClientSecret>()
                .eq(ApplicationClientSecret::getAppId, appId)
                .eq(ApplicationClientSecret::getStatus, "RETIRING")
                .gt(ApplicationClientSecret::getExpiresAt, LocalDateTime.now()));
        ApplicationClientSecret latest = null;
        // 排序键 issued_at 倒序、主键倒序：不使用 LIMIT（MySQL 与 PostgreSQL 方言不同），在内存取首条。
        for (ApplicationClientSecret candidate : candidates) {
            if (latest == null || isLater(candidate, latest)) {
                latest = candidate;
            }
        }
        return latest;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean restoreRetiring(Long id) {
        if (id == null) {
            return false;
        }
        // 条件含状态与宽限：并发下已被吊销或宽限已过的行影响 0 行，不会被复活。
        return baseMapper.restoreRetiring(id, LocalDateTime.now()) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int revokeExpiredRetiring(String appId) {
        if (appId == null || appId.trim().isEmpty()) {
            return 0;
        }
        // 条件含状态与到期时间：宽限内的行、ACTIVE 与 REVOKED 行都不受影响。
        return baseMapper.revokeExpiredRetiring(appId, LocalDateTime.now());
    }

    private Set<String> activeHashes(List<ApplicationClientSecret> rows, LocalDateTime now) {
        Set<String> hashes = new HashSet<>();
        if (rows == null) {
            return hashes;
        }
        for (ApplicationClientSecret row : rows) {
            if (isActiveAndUsable(row, now)) {
                hashes.add(row.getSecretHash());
            }
        }
        return hashes;
    }

    boolean isActiveAndUsable(ApplicationClientSecret row, LocalDateTime now) {
        return row != null && "ACTIVE".equals(row.getStatus()) && row.getSecretHash() != null
                && !row.getSecretHash().isEmpty()
                && (row.getExpiresAt() == null || row.getExpiresAt().isAfter(now))
                && row.getIssuedAt() != null
                && row.getIssuedAt().plus(maxLifetime()).isAfter(now);
    }

    private Duration maxLifetime() {
        Duration maxLifetime = clientSecretLifetimeProperties.getMaxLifetime();
        if (maxLifetime == null || maxLifetime.isZero() || maxLifetime.isNegative()) {
            throw new IllegalStateException("spark.iam.client-secret.max-lifetime must be positive");
        }
        return maxLifetime;
    }

    private boolean isLater(ApplicationClientSecret candidate, ApplicationClientSecret current) {
        LocalDateTime issuedAt = candidate.getIssuedAt();
        LocalDateTime currentIssuedAt = current.getIssuedAt();
        if (issuedAt == null || currentIssuedAt == null) {
            // 缺签发时间的行排在最后，再以主键决胜，保证任何数据下结果确定。
            if (issuedAt != null) {
                return true;
            }
            if (currentIssuedAt != null) {
                return false;
            }
        } else {
            int compared = issuedAt.compareTo(currentIssuedAt);
            if (compared != 0) {
                return compared > 0;
            }
        }
        return candidate.getId() != null && current.getId() != null
                && candidate.getId() > current.getId();
    }
}
