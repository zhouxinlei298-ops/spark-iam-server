package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowExecutionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowExecution;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantFlowExecutionMapper;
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
