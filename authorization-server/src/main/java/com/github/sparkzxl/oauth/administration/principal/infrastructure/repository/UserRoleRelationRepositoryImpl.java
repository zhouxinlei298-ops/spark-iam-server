package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserRoleRelationMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 用户角色关联表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-01-06 16:38:04
 */
@Repository
public class UserRoleRelationRepositoryImpl extends ServiceImpl<UserRoleRelationMapper, UserRoleRelation> implements UserRoleRelationRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserRoleRelation> listByUserId(Long userId) {
        return list(new LambdaQueryWrapper<UserRoleRelation>().eq(UserRoleRelation::getUserId, userId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserRoleRelation> listByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<UserRoleRelation>().in(UserRoleRelation::getUserId, userIds));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserRoleRelation> listByUserIdsAndOrganizationId(List<Long> userIds, long organizationId) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return list(new LambdaQueryWrapper<UserRoleRelation>()
                .in(UserRoleRelation::getUserId, userIds)
                .eq(UserRoleRelation::getOrganizationId, organizationId));
    }

}
