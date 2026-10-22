package org.apollo.oauth.administration.principal.application.convert;

import java.util.List;
import org.apollo.oauth.administration.principal.domain.model.*;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.StationInfo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 关联只读投影与既有 HTTP/RBAC 展示契约之间的映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Mapper
public interface MembershipSnapshotConvert {
    MembershipSnapshotConvert INSTANCE = Mappers.getMapper(MembershipSnapshotConvert.class);

    /**
     * 转换成员用户投影。
     *
     * @param value 成员用户只读投影
     * @return 供既有 HTTP/RBAC 契约展示的用户视图；入参为 null 时返回 null
     */
    UserVO user(MemberSnapshot value);

    /**
     * 批量转换成员用户投影。
     *
     * @param values 成员用户只读投影列表
     * @return 按入参顺序转换的用户视图列表；入参为 null 时返回 null
     */
    List<UserVO> users(List<MemberSnapshot> values);

    /**
     * 转换角色关联投影。
     *
     * @param value 角色关联只读投影
     * @return 供既有 RBAC 契约展示的角色信息；入参为 null 时返回 null
     */
    RoleInfo role(RoleMembershipSnapshot value);

    /**
     * 批量转换角色关联投影。
     *
     * @param values 角色关联只读投影列表
     * @return 按入参顺序转换的角色信息列表；入参为 null 时返回 null
     */
    List<RoleInfo> roles(List<RoleMembershipSnapshot> values);

    /**
     * 转换岗位关联投影。
     *
     * @param value 岗位关联只读投影
     * @return 供既有 RBAC 契约展示的岗位信息；入参为 null 时返回 null
     */
    StationInfo station(StationMembershipSnapshot value);

    /**
     * 批量转换岗位关联投影。
     *
     * @param values 岗位关联只读投影列表
     * @return 按入参顺序转换的岗位信息列表；入参为 null 时返回 null
     */
    List<StationInfo> stations(List<StationMembershipSnapshot> values);

    /**
     * 转换企业关联投影。
     *
     * @param value 企业关联只读投影
     * @return 供既有 RBAC 契约展示的企业信息；入参为 null 时返回 null
     */
    EnterpriseInfo enterprise(EnterpriseMembershipSnapshot value);
}
