package org.apollo.oauth.administration.identity.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.access.infrastructure.entity.*;
import org.apollo.oauth.administration.application.infrastructure.entity.*;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.*;
import org.apollo.oauth.administration.identity.infrastructure.mapper.UserRoleRelationMapper;
import org.apollo.oauth.administration.organization.infrastructure.entity.*;
import org.apollo.oauth.administration.platform.infrastructure.entity.*;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.*;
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
    public Enterprise getEnterpriseByUserId(Long userId, long organizationId) {
        return baseMapper.getEnterpriseByUserId(userId, organizationId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Role> roleListByUserId(Long userId, long organizationId) {
        return baseMapper.roleListByUserId(userId, organizationId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Station> stationListByUserId(Long userId, long organizationId) {
        return baseMapper.stationListByUserId(userId, organizationId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<User> userListByOrganizationIdList(List<Long> organizationIdList) {
        return baseMapper.userListByOrganizationIdList(organizationIdList);
    }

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

    /**
     * {@inheritDoc}
     */
    @Override
    public List<User> userListBySocialCreditCodeList(List<String> socialCreditCodeList) {
        return baseMapper.userListBySocialCreditCodeList(socialCreditCodeList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public User getUserByOrganizationIdAndPhoneIndex(List<Long> organizationIdList, String tenantId, String phoneEqIdx) {
        return baseMapper.getUserByOrganizationIdAndPhoneIndex(organizationIdList, tenantId, phoneEqIdx);
    }
}
