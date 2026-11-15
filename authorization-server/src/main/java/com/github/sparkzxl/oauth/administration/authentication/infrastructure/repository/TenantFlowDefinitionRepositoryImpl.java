package com.github.sparkzxl.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowDefinitionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowDefinition;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper.TenantFlowDefinitionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户Flow定义 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-02 16:29:50
 */
@Repository
public class TenantFlowDefinitionRepositoryImpl extends ServiceImpl<TenantFlowDefinitionMapper, TenantFlowDefinition> implements TenantFlowDefinitionRepository {

}
