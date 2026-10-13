package org.apollo.oauth.administration.platform.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.platform.domain.repository.TenantFlowGroupRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.TenantFlowGroup;
import org.apollo.oauth.administration.platform.infrastructure.mapper.TenantFlowGroupMapper;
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
