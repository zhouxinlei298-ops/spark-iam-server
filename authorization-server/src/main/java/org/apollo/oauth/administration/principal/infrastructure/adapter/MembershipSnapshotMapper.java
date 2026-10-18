package org.apollo.oauth.administration.principal.infrastructure.adapter;

import org.apollo.oauth.administration.principal.domain.model.*;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.entity.Role;
import org.apollo.oauth.administration.principal.infrastructure.entity.Station;
import org.apollo.oauth.administration.principal.infrastructure.entity.Enterprise;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/** 持久化记录只在 owner 适配层转为不含凭据的只读投影。 */
@Mapper
public interface MembershipSnapshotMapper {
    MembershipSnapshotMapper INSTANCE = Mappers.getMapper(MembershipSnapshotMapper.class);
    MemberSnapshot snapshot(User value);
    RoleMembershipSnapshot snapshot(Role value);
    StationMembershipSnapshot snapshot(Station value);
    EnterpriseMembershipSnapshot snapshot(Enterprise value);
}
