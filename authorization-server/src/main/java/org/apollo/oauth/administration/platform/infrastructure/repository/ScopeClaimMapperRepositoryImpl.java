package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.platform.domain.repository.ScopeClaimMapperRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.ScopeClaimMapper;
import org.apollo.oauth.administration.platform.infrastructure.mapper.ScopeClaimMapperMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * Scope扩展声明映射器 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:01:24
 */
@Repository
public class ScopeClaimMapperRepositoryImpl extends ServiceImpl<ScopeClaimMapperMapper, ScopeClaimMapper> implements ScopeClaimMapperRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ScopeClaimMapper> listEnabledByScopeCodes(Collection<String> scopeCodes) {
        if (scopeCodes == null || scopeCodes.isEmpty()) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<ScopeClaimMapper>()
                .in(ScopeClaimMapper::getScopeCode, scopeCodes)
                .eq(ScopeClaimMapper::getEnabled, Boolean.TRUE)
                .orderByAsc(ScopeClaimMapper::getSortOrder));
    }
}
