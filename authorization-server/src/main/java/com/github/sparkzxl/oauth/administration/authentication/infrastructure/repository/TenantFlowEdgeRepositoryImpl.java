package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowEdgeRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowEdge;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantFlowEdgeMapper;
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
