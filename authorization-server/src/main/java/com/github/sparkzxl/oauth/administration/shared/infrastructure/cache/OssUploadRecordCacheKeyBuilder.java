package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 附件记录缓存 key。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public class OssUploadRecordCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getTenant() {
        return "";
    }

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getPrefix() {
        return CacheKeyDefinition.OSS_UPLOAD_RECORD;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return Duration.ofHours(8);
    }
}
