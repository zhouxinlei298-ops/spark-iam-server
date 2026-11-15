package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Arrays;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssConfigPublicationMapper;
import org.springframework.stereotype.Repository;

/**
 * OSS配置发布任务 仓储实现类
 *
 * @author zhouxinlei
 * @see OssConfigPublicationRepository
 * @since 2026-10-06 15:28:24
 */
@Repository
public class OssConfigPublicationRepositoryImpl
        extends ServiceImpl<OssConfigPublicationMapper, OssConfigPublication>
        implements OssConfigPublicationRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public OssConfigPublication findRequest(long targetId, String requestId) {
        return getOne(publicationQuery()
                .eq(OssConfigPublication::getTargetId, targetId)
                .eq(OssConfigPublication::getRequestId, requestId), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssConfigPublication findVersion(long targetId, long version) {
        return getOne(publicationQuery()
                .eq(OssConfigPublication::getTargetId, targetId)
                .eq(OssConfigPublication::getPublicationVersion, version), false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void supersedeOlder(long targetId, long version, String supersededStatus,
                               String pendingStatus, String publishingStatus, String failedStatus) {
        LambdaUpdateWrapper<OssConfigPublication> updater = Wrappers.lambdaUpdate();
        updater.set(OssConfigPublication::getStatus, supersededStatus)
                .eq(OssConfigPublication::getTargetId, targetId)
                .lt(OssConfigPublication::getPublicationVersion, version)
                .in(OssConfigPublication::getStatus, Arrays.asList(
                        pendingStatus, publishingStatus, failedStatus));
        update(updater);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OssConfigPublication> findPublishedPayloads(String publishedStatus,
                                                            long afterId, int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("OSS发布快照读取数量非法");
        }
        LambdaQueryWrapper<OssConfigPublication> query = Wrappers.lambdaQuery();
        query.select(OssConfigPublication::getId, OssConfigPublication::getPayloadJson)
                .eq(OssConfigPublication::getStatus, publishedStatus)
                .gt(OssConfigPublication::getId, afterId)
                .orderByAsc(OssConfigPublication::getId);
        return page(new Page<>(1, limit, false), query).getRecords();
    }

    private static LambdaQueryWrapper<OssConfigPublication> publicationQuery() {
        return Wrappers.lambdaQuery(OssConfigPublication.class)
                .select(OssConfigPublication::getId,
                        OssConfigPublication::getTargetId,
                        OssConfigPublication::getRequestId,
                        OssConfigPublication::getSchemaVersion,
                        OssConfigPublication::getPublicationVersion,
                        OssConfigPublication::getPayloadJson,
                        OssConfigPublication::getPayloadSha256,
                        OssConfigPublication::getStatus,
                        OssConfigPublication::getRetryCount,
                        OssConfigPublication::getNextRetryAt,
                        OssConfigPublication::getPublishedAt,
                        OssConfigPublication::getErrorCode,
                        OssConfigPublication::getFencingToken,
                        OssConfigPublication::getCreatedAt,
                        OssConfigPublication::getCreatedBy,
                        OssConfigPublication::getUpdatedAt,
                        OssConfigPublication::getUpdatedBy);
    }
}
