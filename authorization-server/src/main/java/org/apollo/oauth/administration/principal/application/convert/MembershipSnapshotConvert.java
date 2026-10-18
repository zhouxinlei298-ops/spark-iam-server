package org.apollo.oauth.administration.principal.application.convert;

import java.util.List;
import org.apollo.oauth.administration.principal.domain.model.*;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.StationInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/** 关联只读投影与既有 HTTP/RBAC 展示契约之间的映射。 */
@Mapper
public interface MembershipSnapshotConvert {
    MembershipSnapshotConvert INSTANCE = Mappers.getMapper(MembershipSnapshotConvert.class);
    UserVO user(MemberSnapshot value);
    List<UserVO> users(List<MemberSnapshot> values);
    RoleInfo role(RoleMembershipSnapshot value);
    List<RoleInfo> roles(List<RoleMembershipSnapshot> values);
    StationInfo station(StationMembershipSnapshot value);
    List<StationInfo> stations(List<StationMembershipSnapshot> values);
    EnterpriseInfo enterprise(EnterpriseMembershipSnapshot value);
}
