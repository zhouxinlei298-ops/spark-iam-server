package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.oauth.administration.shared.interfaces.support.AdministrationAttributeConditionMapper;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.OrganizationRoleStationAssignmentRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBAC0AssignmentRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBAC2AssignmentRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBACAssignmentRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.OrganizationRoleRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.OrganizationRoleStationRef;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBAC0Ref;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBAC1Ref;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBAC2Ref;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RBACRef;
import com.github.sparkzxl.integration.admin.api.principal.user.UserAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ChangePasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.ForgotPasswordCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.query.UserQuery;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC0DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBAC2DTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RBACDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC0Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC1Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBAC2Data;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RBACData;
import com.github.sparkzxl.integration.admin.api.principal.access.ref.RoleRef;
import com.github.sparkzxl.integration.admin.api.principal.enterprise.ref.EnterpriseRef;

import com.github.sparkzxl.integration.admin.api.principal.organization.ref.OrganizationRef;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.ref.StationRef;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.principal.application.model.*;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.principal.interfaces.support.RbacDataQueryAdapter;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationRoleStationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleData;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationRoleStationData;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 * @see UserAdministrationOperations
 * @see UserService
 * @see UserPageVO
 */
@Service
@DubboService
@RequiredArgsConstructor
public class UserAdministrationOperationsDubboImpl implements UserAdministrationOperations {

    private final UserService userService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * 通过 Dubbo 执行 RBAC 用户分页。
     *
     * <p>该入口固定调用 {@code pageByRbac}，因此必须存在可信租户上下文；查询条件和结果注入开关保持独立。</p>
     *
     * @param query 用户分页查询参数
     * @return 用户分页结果；参数为空时返回空页
     */
    @Override
    public PageResult<UserResult> pageUsers(UserPageQuery query) {
        consumerGuard.assertAllowed();
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        UserDTO userDto = toUserDto(query);
        Page<UserPageVO> voPage = userService.pageByRbac(
                new Page<>(query.getCurrent(), query.getSize()), userDto);
        List<UserResult> records = voPage.getRecords().stream()
                .map(UserAdministrationOperationsDubboImpl::toUserResultFromPage)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> listUsers(UserQuery query) {
        consumerGuard.assertAllowed();
        UserDTO userDto = toUserDto(query);
        List<UserVO> userVos = userService.list(userDto);
        return userVos.stream()
                .map(UserAdministrationOperationsDubboImpl::toUserResult)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserById(Long id) {
        consumerGuard.assertAllowed();
        return toUserResult(userService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByCode(String code) {
        consumerGuard.assertAllowed();
        return toUserResult(userService.getByCode(code));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByUsername(String username) {
        consumerGuard.assertAllowed();
        return toUserResult(userService.getByUsername(username));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumber(String phoneNumber) {
        consumerGuard.assertAllowed();
        return toUserResult(userService.getByPhoneNumber(phoneNumber));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserWriteResult saveUser(UserSaveCommand command) {
        consumerGuard.assertAllowed();
        return UserWriteResult.of(userService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserWriteResult updateUser(UserUpdateCommand command) {
        consumerGuard.assertAllowed();
        return UserWriteResult.of(userService.updateById(toUpdateDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult changePassword(ChangePasswordCommand command) {
        consumerGuard.assertAllowed();
        UserPasswordDTO dto = new UserPasswordDTO();
        dto.setId(command.getId());
        dto.setOriginalPassword(command.getOriginalPassword());
        dto.setPassword(command.getPassword());
        return UserActionResult.of(userService.changePassword(dto));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult forgotPassword(ForgotPasswordCommand command) {
        consumerGuard.assertAllowed();
        ForgotPasswordDTO dto = new ForgotPasswordDTO();
        dto.setPhoneNumber(command.getPhoneNumber());
        dto.setVerificationCode(command.getVerificationCode());
        dto.setPassword(command.getPassword());
        return UserActionResult.of(userService.forgotPassword(dto));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserById(Long id) {
        consumerGuard.assertAllowed();
        return UserActionResult.of(userService.deleteById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserActionResult deleteUserPhysicalById(Long id) {
        consumerGuard.assertAllowed();
        return UserActionResult.of(userService.deletePhysicalById(id));
    }

    // --- 转换辅助方法 ---

    private static UserDTO toUserDto(UserPageQuery query) {
        UserDTO dto = new UserDTO();
        dto.setUserType(query.getUserType());
        dto.setUserCode(query.getUserCode());
        dto.setUserIdList(query.getUserIdList());
        dto.setUsername(query.getUsername());
        dto.setName(query.getName());
        dto.setNickname(query.getNickname());
        dto.setEmail(query.getEmail());
        dto.setBirthdate(query.getBirthdate());
        dto.setGender(query.getGender());
        dto.setPhoneNumber(query.getPhoneNumber());
        dto.setAddress(query.getAddress());
        dto.setAvatar(query.getAvatar());
        dto.setPositionStatus(query.getPositionStatus());
        dto.setStatus(query.getStatus());
        dto.setConditionList(AdministrationAttributeConditionMapper.toDomain(query.getConditionList()));
        dto.setRbacDataQuery(RbacDataQueryAdapter.toInternal(query.getRbacDataQuery()));
        dto.setRbacDataEnabled(query.getRbacDataEnabled());
        return dto;
    }

    private static UserDTO toUserDto(UserQuery query) {
        if (query == null) {
            return new UserDTO();
        }
        UserDTO dto = new UserDTO();
        dto.setUserType(query.getUserType());
        dto.setUserCode(query.getUserCode());
        dto.setUserIdList(query.getUserIdList());
        dto.setUsername(query.getUsername());
        dto.setName(query.getName());
        dto.setNickname(query.getNickname());
        dto.setEmail(query.getEmail());
        dto.setBirthdate(query.getBirthdate());
        dto.setGender(query.getGender());
        dto.setPhoneNumber(query.getPhoneNumber());
        dto.setAddress(query.getAddress());
        dto.setAvatar(query.getAvatar());
        dto.setPositionStatus(query.getPositionStatus());
        dto.setStatus(query.getStatus());
        return dto;
    }

    private static UserSaveDTO toSaveDto(UserSaveCommand command) {
        if (command == null) {
            return null;
        }
        UserSaveDTO dto = new UserSaveDTO();
        dto.setUserType(command.getUserType());
        dto.setRbacModel(command.getRbacModel());
        dto.setUsername(command.getUsername());
        dto.setName(command.getName());
        dto.setNickname(command.getNickname());
        dto.setPassword(command.getPassword());
        dto.setOrganizationId(command.getOrganizationId());
        dto.setEmail(command.getEmail());
        dto.setBirthdate(command.getBirthdate());
        dto.setGender(command.getGender());
        dto.setPhoneNumber(command.getPhoneNumber());
        dto.setAddress(command.getAddress());
        dto.setAvatar(com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(command.getAvatar()));
        dto.setPositionStatus(command.getPositionStatus());
        dto.setStatus(command.getStatus());
        dto.setRbacData(toRbacDto(command.getRbacData()));
        dto.setCustomData(command.getCustomData() == null
                ? null : new LinkedHashMap<>(command.getCustomData()));
        return dto;
    }

    private static OrganizationSaveDTO toOrgSaveDto(OrganizationSaveCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationSaveDTO dto = new OrganizationSaveDTO();
        dto.setLabel(command.getLabel());
        dto.setAbbreviation(command.getAbbreviation());
        dto.setOrganizationType(command.getOrganizationType());
        dto.setOrganizationTypeName(command.getOrganizationTypeName());
        dto.setParentId(command.getParentId());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        dto.setCheckLabel(command.getCheckLabel());
        dto.setCustomData(command.getCustomData() == null
                ? null : new LinkedHashMap<>(command.getCustomData()));
        return dto;
    }

    private static RBACDTO toRbacDto(RBACAssignmentRef command) {
        if (command == null) {
            return null;
        }
        RBACDTO dto = new RBACDTO();
        dto.setRbac0(toRbac0Dto(command.getRbac0()));
        dto.setRbac2(toRbac2Dto(command.getRbac2()));
        return dto;
    }

    private static RBAC0DTO toRbac0Dto(RBAC0AssignmentRef command) {
        if (command == null) {
            return null;
        }
        RBAC0DTO dto = new RBAC0DTO();
        dto.setOrganizationId(command.getOrganizationId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setRoleIdList(command.getRoleIdList());
        dto.setStationIdList(command.getStationIdList());
        return dto;
    }

    private static RBAC2DTO toRbac2Dto(RBAC2AssignmentRef command) {
        if (command == null) {
            return null;
        }
        RBAC2DTO dto = new RBAC2DTO();
        if (command.getDataList() == null) {
            dto.setDataList(Collections.emptyList());
        } else {
            dto.setDataList(command.getDataList().stream()
                    .map(UserAdministrationOperationsDubboImpl::toOrgRoleStationDto)
                    .collect(Collectors.toList()));
        }
        return dto;
    }

    private static OrganizationRoleStationDTO toOrgRoleStationDto(OrganizationRoleStationAssignmentRef command) {
        if (command == null) {
            return null;
        }
        OrganizationRoleStationDTO dto = new OrganizationRoleStationDTO();
        dto.setOrganizationId(command.getOrganizationId());
        dto.setRoleIdList(command.getRoleIdList());
        dto.setStationIdList(command.getStationIdList());
        return dto;
    }

    private static UserUpdateDTO toUpdateDto(UserUpdateCommand command) {
        if (command == null) {
            return null;
        }
        UserUpdateDTO dto = new UserUpdateDTO();
        dto.setId(command.getId());
        dto.setUserType(command.getUserType());
        dto.setRbacModel(command.getRbacModel());
        dto.setUsername(command.getUsername());
        dto.setName(command.getName());
        dto.setNickname(command.getNickname());
        dto.setEmail(command.getEmail());
        dto.setBirthdate(command.getBirthdate());
        dto.setGender(command.getGender());
        dto.setPhoneNumber(command.getPhoneNumber());
        dto.setAddress(command.getAddress());
        dto.setAvatar(com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(command.getAvatar()));
        dto.setPositionStatus(command.getPositionStatus());
        dto.setStatus(command.getStatus());
        dto.setRbacData(toRbacDto(command.getRbacData()));
        // 扩展属性按键合并：updateExtendedAttribute 只覆盖传入的键，未传键保持原值。
        dto.setCustomData(command.getCustomData() == null
                ? null : new LinkedHashMap<>(command.getCustomData()));
        // 显式清空指令透传：与对应命令字段传空配对生效（清列 + 删保护投影）。
        dto.setProtectedClearFieldCodes(command.getProtectedClearFieldCodes() == null
                ? null : new ArrayList<>(command.getProtectedClearFieldCodes()));
        return dto;
    }

    private static UserResult toUserResult(UserVO vo) {
        if (vo == null) {
            return null;
        }
        return UserResult.builder()
                .id(vo.getId())
                .userCode(vo.getUserCode())
                .userType(vo.getUserType())
                .userTypeName(vo.getUserTypeName())
                .rbacModel(vo.getRbacModel())
                .rbacModelName(vo.getRbacModelName())
                .username(vo.getUsername())
                .name(vo.getName())
                .nickname(vo.getNickname())
                .emailMasked(vo.getEmail())
                .emailVerified(vo.getEmailVerified())
                .birthdate(vo.getBirthdate())
                .gender(vo.getGender())
                .phoneNumberMasked(vo.getPhoneNumber())
                .phoneNumberVerified(vo.getPhoneNumberVerified())
                .address(vo.getAddress())
                .avatar(com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(vo.getAvatar()))
                .positionStatus(vo.getPositionStatus())
                .positionStatusName(vo.getPositionStatusName())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .rbacData(toRbacResult(vo.getRbacData()))
                .createdAt(vo.getCreatedAt())
                .customData(vo.getCustomData())
                .build();
    }

    private static UserResult toUserResultFromPage(UserPageVO vo) {
        if (vo == null) {
            return null;
        }
        return UserResult.builder()
                .id(vo.getId())
                .userCode(vo.getUserCode())
                .userType(vo.getUserType())
                .userTypeName(vo.getUserTypeName())
                .rbacModel(vo.getRbacModel())
                .rbacModelName(vo.getRbacModelName())
                .username(vo.getUsername())
                .name(vo.getName())
                .nickname(vo.getNickname())
                .emailMasked(vo.getEmail())
                .emailVerified(vo.getEmailVerified())
                .birthdate(vo.getBirthdate())
                .gender(vo.getGender())
                .phoneNumberMasked(vo.getPhoneNumber())
                .phoneNumberVerified(vo.getPhoneNumberVerified())
                .address(vo.getAddress())
                .avatar(com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(vo.getAvatar()))
                .positionStatus(vo.getPositionStatus())
                .positionStatusName(vo.getPositionStatusName())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .rbacData(toRbacResult(vo.getRbacData()))
                .organizationCount(vo.getOrganizationCount())
                .createdAt(vo.getCreatedAt())
                .customData(vo.getCustomData())
                .build();
    }

    // --- RBAC 转换辅助方法（服务端共享 BO -> 协议无关结果） ---

    private static RBACRef toRbacResult(RBACData data) {
        if (data == null) {
            return null;
        }
        return RBACRef.builder()
                .rbacModel(data.getRbacModel())
                .rbacModelName(data.getRbacModelName())
                .rbac0(toRbac0Result(data.getRbac0()))
                .rbac1(toRbac1Result(data.getRbac1()))
                .rbac2(toRbac2Result(data.getRbac2()))
                .build();
    }

    private static RBAC0Ref toRbac0Result(RBAC0Data data) {
        if (data == null) {
            return null;
        }
        return RBAC0Ref.builder()
                .organization(toOrganizationRef(data.getOrganization()))
                .enterprise(toEnterpriseRef(data.getEnterprise()))
                .roleList(toRoleRefList(data.getRoleList()))
                .stationList(toStationRefList(data.getStationList()))
                .build();
    }

    private static RBAC1Ref toRbac1Result(RBAC1Data data) {
        if (data == null) {
            return null;
        }
        List<OrganizationRoleRef> orgList = data.getOrganizationList() == null
                ? Collections.emptyList()
                : data.getOrganizationList().stream()
                  .map(UserAdministrationOperationsDubboImpl::toOrganizationRoleResult)
                  .collect(Collectors.toList());
        return RBAC1Ref.builder()
                .organizationList(orgList)
                .roleList(toRoleRefList(data.getRoleList()))
                .build();
    }

    private static RBAC2Ref toRbac2Result(RBAC2Data data) {
        if (data == null) {
            return null;
        }
        return RBAC2Ref.builder()
                .data(toOrganizationRoleStationResult(data.getData()))
                .dataList(data.getDataList() == null
                        ? Collections.emptyList()
                        : data.getDataList().stream()
                          .map(UserAdministrationOperationsDubboImpl::toOrganizationRoleStationResult)
                          .collect(Collectors.toList()))
                .build();
    }

    private static OrganizationRoleRef toOrganizationRoleResult(OrganizationRoleData data) {
        if (data == null) {
            return null;
        }
        return OrganizationRoleRef.builder()
                .id(data.getId())
                .type(data.getType())
                .typeName(data.getTypeName())
                .name(data.getName())
                .roleList(toRoleRefList(data.getRoleList()))
                .build();
    }

    private static OrganizationRoleStationRef toOrganizationRoleStationResult(OrganizationRoleStationData data) {
        if (data == null) {
            return null;
        }
        return OrganizationRoleStationRef.builder()
                .organization(toOrganizationRef(data.getOrganization()))
                .roleList(toRoleRefList(data.getRoleList()))
                .stationList(toStationRefList(data.getStationList()))
                .build();
    }

    private static OrganizationRef toOrganizationRef(OrganizationInfo info) {
        if (info == null) {
            return null;
        }
        return OrganizationRef.builder()
                .id(info.getId())
                .label(info.getLabel())
                .abbreviation(info.getAbbreviation())
                .organizationType(info.getOrganizationType())
                .organizationTypeName(info.getOrganizationTypeName())
                .parentId(info.getParentId())
                .parentName(info.getParentName())
                .status(info.getStatus())
                .build();
    }

    private static EnterpriseRef toEnterpriseRef(EnterpriseInfo info) {
        if (info == null) {
            return null;
        }
        return EnterpriseRef.builder()
                .id(info.getId())
                .socialCreditCode(info.getSocialCreditCode())
                .enterpriseName(info.getEnterpriseName())
                .enterpriseType(info.getEnterpriseType())
                .enterpriseTypeName(info.getEnterpriseTypeName())
                .status(info.getStatus())
                .build();
    }

    private static List<RoleRef> toRoleRefList(List<RoleInfo> roleList) {
        if (roleList == null || roleList.isEmpty()) {
            return Collections.emptyList();
        }
        return roleList.stream()
                .map(UserAdministrationOperationsDubboImpl::toRoleRef)
                .collect(Collectors.toList());
    }

    private static RoleRef toRoleRef(RoleInfo info) {
        if (info == null) {
            return null;
        }
        return RoleRef.builder()
                .id(info.getId())
                .type(info.getType())
                .typeName(info.getTypeName())
                .code(info.getCode())
                .name(info.getName())
                .status(info.getStatus())
                .statusName(info.getStatusName())
                .build();
    }

    private static List<StationRef> toStationRefList(List<StationInfo> stationList) {
        if (stationList == null || stationList.isEmpty()) {
            return Collections.emptyList();
        }
        return stationList.stream()
                .map(UserAdministrationOperationsDubboImpl::toStationRef)
                .collect(Collectors.toList());
    }

    private static StationRef toStationRef(StationInfo info) {
        if (info == null) {
            return null;
        }
        return StationRef.builder()
                .id(info.getId())
                .code(info.getCode())
                .name(info.getName())
                .status(info.getStatus())
                .statusName(info.getStatusName())
                .build();
    }
}
