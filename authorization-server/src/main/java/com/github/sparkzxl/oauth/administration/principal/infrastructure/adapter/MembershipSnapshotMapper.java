package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.domain.model.*;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * 持久化记录只在 owner 适配层转为不含凭据的只读投影。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Mapper
public interface MembershipSnapshotMapper {
    MembershipSnapshotMapper INSTANCE = Mappers.getMapper(MembershipSnapshotMapper.class);

    /**
     * 将用户持久化记录转换为成员只读投影。
     *
     * @param value 用户持久化记录
     * @return 不含持久化行为的用户投影；入参为 null 时返回 null
     */
    MemberSnapshot snapshot(User value);

    /**
     * 将角色持久化记录转换为角色只读投影。
     *
     * @param value 角色持久化记录
     * @return 不含持久化行为的角色投影；入参为 null 时返回 null
     */
    RoleMembershipSnapshot snapshot(Role value);

    /**
     * 将岗位持久化记录转换为岗位只读投影。
     *
     * @param value 岗位持久化记录
     * @return 不含持久化行为的岗位投影；入参为 null 时返回 null
     */
    StationMembershipSnapshot snapshot(Station value);

    /**
     * 将企业持久化记录转换为企业只读投影。
     *
     * @param value 企业持久化记录
     * @return 不含持久化行为的企业投影；入参为 null 时返回 null
     */
    EnterpriseMembershipSnapshot snapshot(Enterprise value);
}
