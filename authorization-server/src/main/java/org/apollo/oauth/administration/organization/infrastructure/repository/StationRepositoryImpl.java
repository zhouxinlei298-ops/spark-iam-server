package org.apollo.oauth.administration.organization.infrastructure.repository;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import org.apollo.oauth.administration.organization.domain.repository.StationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Station;
import org.apollo.oauth.administration.organization.infrastructure.mapper.StationMapper;
import org.apollo.oauth.administration.shared.infrastructure.cache.StationCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 岗位信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class StationRepositoryImpl extends SuperCacheServiceImpl<StationMapper, Station> implements StationRepository {

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new StationCacheKeyBuilder();
    }
}
