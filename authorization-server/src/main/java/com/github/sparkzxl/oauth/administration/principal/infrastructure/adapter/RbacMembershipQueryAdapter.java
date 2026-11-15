package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.github.sparkzxl.oauth.administration.principal.domain.query.RbacMembershipQuery;
import com.github.sparkzxl.oauth.administration.principal.domain.model.*;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserRoleRelationMapper;

/**
 * 复用既有联表 SQL；不增加查询、缓存或故障降级。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class RbacMembershipQueryAdapter implements RbacMembershipQuery {
    private final UserRoleRelationMapper mapper;
    @Override
    public EnterpriseMembershipSnapshot getEnterpriseByUserId(Long userId, long organizationId) {
        return MembershipSnapshotMapper.INSTANCE.snapshot(mapper.getEnterpriseByUserId(userId, organizationId));
    }
    @Override
    public List<RoleMembershipSnapshot> roleListByUserId(Long userId, long organizationId) {
        return mapper.roleListByUserId(userId, organizationId).stream().map(value -> MembershipSnapshotMapper.INSTANCE.snapshot(value)).collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), java.util.Collections::unmodifiableList));
    }
    @Override
    public List<StationMembershipSnapshot> stationListByUserId(Long userId, long organizationId) {
        return mapper.stationListByUserId(userId, organizationId).stream().map(value -> MembershipSnapshotMapper.INSTANCE.snapshot(value)).collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), java.util.Collections::unmodifiableList));
    }
}
