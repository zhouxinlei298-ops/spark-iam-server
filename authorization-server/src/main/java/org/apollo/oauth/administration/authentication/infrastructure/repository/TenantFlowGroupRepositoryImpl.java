package org.apollo.oauth.administration.authentication.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.authentication.domain.repository.TenantFlowGroupRepository;
import org.apollo.oauth.administration.authentication.infrastructure.entity.TenantFlowGroup;
import org.apollo.oauth.administration.authentication.infrastructure.mapper.TenantFlowGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 租户Flow组定义 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Repository
public class TenantFlowGroupRepositoryImpl
        extends ServiceImpl<TenantFlowGroupMapper, TenantFlowGroup>
        implements TenantFlowGroupRepository {

}
