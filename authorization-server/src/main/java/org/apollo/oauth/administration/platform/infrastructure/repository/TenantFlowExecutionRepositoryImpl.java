package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.TenantFlowExecutionRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowExecution;
import org.apollo.oauth.administration.platform.infrastructure.mapper.TenantFlowExecutionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户Flow执行步骤 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Repository
public class TenantFlowExecutionRepositoryImpl extends ServiceImpl<TenantFlowExecutionMapper, TenantFlowExecution> implements TenantFlowExecutionRepository {

}
