package org.apollo.oauth.administration.organization.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationScopeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationScope;
import org.apollo.oauth.administration.organization.infrastructure.mapper.OrganizationScopeMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 组织范围 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-09-16
 */
@Repository
public class OrganizationScopeRepositoryImpl extends ServiceImpl<OrganizationScopeMapper, OrganizationScope> implements OrganizationScopeRepository {

}
