package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.TenantFlowEdgeRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowEdge;
import org.apollo.oauth.administration.platform.infrastructure.mapper.TenantFlowEdgeMapper;
import org.springframework.stereotype.Repository;

/**
 * 租户流程连线仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-04
 */
@Repository
public class TenantFlowEdgeRepositoryImpl extends ServiceImpl<TenantFlowEdgeMapper, TenantFlowEdge>
        implements TenantFlowEdgeRepository {
}
