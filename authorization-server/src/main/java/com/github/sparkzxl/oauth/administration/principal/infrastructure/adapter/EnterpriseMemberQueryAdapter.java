package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.github.sparkzxl.oauth.administration.principal.domain.query.EnterpriseMemberQuery;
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
public class EnterpriseMemberQueryAdapter implements EnterpriseMemberQuery {
    private final UserRoleRelationMapper mapper;
    @Override
    public List<MemberSnapshot> userListBySocialCreditCodeList(List<String> socialCreditCodeList) {
        return mapper.userListBySocialCreditCodeList(socialCreditCodeList).stream().map(value -> MembershipSnapshotMapper.INSTANCE.snapshot(value)).collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(), java.util.Collections::unmodifiableList));
    }
}
