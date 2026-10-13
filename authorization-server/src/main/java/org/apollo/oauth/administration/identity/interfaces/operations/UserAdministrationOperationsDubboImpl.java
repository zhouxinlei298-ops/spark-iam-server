package org.apollo.oauth.administration.identity.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.access.application.model.RBAC0DTO;
import org.apollo.oauth.administration.access.application.model.RBAC2DTO;
import org.apollo.oauth.administration.access.application.model.RBACDTO;
import org.apollo.oauth.administration.access.infrastructure.entity.RBAC0Data;
import org.apollo.oauth.administration.access.infrastructure.entity.RBAC1Data;
import org.apollo.oauth.administration.access.infrastructure.entity.RBAC2Data;
import org.apollo.oauth.administration.access.infrastructure.entity.RBACData;
import org.apollo.oauth.administration.api.access.RoleResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.identity.ChangePasswordCommand;
import org.apollo.oauth.administration.api.identity.ForgotPasswordCommand;
import org.apollo.oauth.administration.api.identity.OrganizationRoleResult;
import org.apollo.oauth.administration.api.identity.OrganizationRoleStationCommand;
import org.apollo.oauth.administration.api.identity.OrganizationRoleStationResult;
import org.apollo.oauth.administration.api.identity.RBAC0Command;
import org.apollo.oauth.administration.api.identity.RBAC0Result;
import org.apollo.oauth.administration.api.identity.RBAC1Result;
import org.apollo.oauth.administration.api.identity.RBAC2Command;
import org.apollo.oauth.administration.api.identity.RBAC2Result;
import org.apollo.oauth.administration.api.identity.RBACCommand;
import org.apollo.oauth.administration.api.identity.RBACResult;
import org.apollo.oauth.administration.api.identity.UserAdministrationOperations;
import org.apollo.oauth.administration.api.identity.UserPageQuery;
import org.apollo.oauth.administration.api.identity.UserQuery;
import org.apollo.oauth.administration.api.identity.UserRegistrationCommand;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.identity.UserSaveCommand;
import org.apollo.oauth.administration.api.identity.UserUpdateCommand;
import org.apollo.oauth.administration.api.organization.OrganizationResult;
import org.apollo.oauth.administration.api.organization.OrganizationSaveCommand;
import org.apollo.oauth.administration.api.organization.StationResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.identity.application.model.ForgotPasswordDTO;
import org.apollo.oauth.administration.identity.application.model.UserDTO;
import org.apollo.oauth.administration.identity.application.model.UserPageVO;
import org.apollo.oauth.administration.identity.application.model.UserPasswordDTO;
import org.apollo.oauth.administration.identity.application.model.UserRegistrationDTO;
import org.apollo.oauth.administration.identity.application.model.UserSaveDTO;
import org.apollo.oauth.administration.identity.application.model.UserUpdateDTO;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.application.service.UserService;
import org.apollo.oauth.administration.organization.application.model.OrganizationRoleStationDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationRoleData;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationRoleStationData;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.StationInfo;
import org.springframework.stereotype.Service;

/**
 * 用户管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class UserAdministrationOperationsDubboImpl implements UserAdministrationOperations {

    private final UserService userService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<UserResult> pageUsers(UserPageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        UserDTO userDto = toUserDto(query);
        Page<UserPageVO> voPage = userService.page(new Page<>(query.getCurrent(), query.getSize()), userDto);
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
        return toUserResult(userService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByCode(String code) {
        return toUserResult(userService.getByCode(code));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByUsername(String username) {
        return toUserResult(userService.getByUsername(username));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumber(String phoneNumber) {
        return toUserResult(userService.getByPhoneNumber(phoneNumber));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserResult getUserByPhoneNumberAndOrganizationId(String phoneNumber, Long organizationId) {
        return toUserResult(userService.getByPhoneNumberAndOrganizationId(phoneNumber, organizationId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveUser(UserSaveCommand command) {
        return userService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateUser(UserUpdateCommand command) {
        return userService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean changePassword(ChangePasswordCommand command) {
        UserPasswordDTO dto = new UserPasswordDTO();
        dto.setId(command.getId());
        dto.setOriginalPassword(command.getOriginalPassword());
        dto.setPassword(command.getPassword());
        return userService.changePassword(dto);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean forgotPassword(ForgotPasswordCommand command) {
        ForgotPasswordDTO dto = new ForgotPasswordDTO();
        dto.setPhoneNumber(command.getPhoneNumber());
        dto.setVerificationCode(command.getVerificationCode());
        dto.setPassword(command.getPassword());
        return userService.forgotPassword(dto);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateUserCustomData(UserUpdateCommand command) {
        return userService.updateCustomData(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserById(Long id) {
        return userService.deleteById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteUserPhysicalById(Long id) {
        return userService.deletePhysicalById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long registerUser(UserRegistrationCommand command) {
        UserRegistrationDTO dto = new UserRegistrationDTO();
        UserSaveDTO userSaveDto = toSaveDto(command.getUser());
        // registerUser() 会绑定 rbac0.organizationId，因此 rbacData 不能为空。
        if (userSaveDto != null && userSaveDto.getRbacData() == null) {
            RBACDTO rbacData = new RBACDTO();
            rbacData.setRbac0(new RBAC0DTO());
            userSaveDto.setRbacData(rbacData);
        }
        dto.setUser(userSaveDto);
        dto.setOrganization(toOrgSaveDto(command.getOrganization()));
        return userService.registerUser(dto);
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
        dto.setAvatar(command.getAvatar());
        dto.setPositionStatus(command.getPositionStatus());
        dto.setStatus(command.getStatus());
        dto.setRbacData(toRbacDto(command.getRbacData()));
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
                ? null : new com.alibaba.fastjson.JSONObject(command.getCustomData()));
        return dto;
    }

    private static RBACDTO toRbacDto(RBACCommand command) {
        if (command == null) {
            return null;
        }
        RBACDTO dto = new RBACDTO();
        dto.setRbac0(toRbac0Dto(command.getRbac0()));
        dto.setRbac2(toRbac2Dto(command.getRbac2()));
        return dto;
    }

    private static RBAC0DTO toRbac0Dto(RBAC0Command command) {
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

    private static RBAC2DTO toRbac2Dto(RBAC2Command command) {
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

    private static OrganizationRoleStationDTO toOrgRoleStationDto(OrganizationRoleStationCommand command) {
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
        dto.setAvatar(command.getAvatar());
        dto.setPositionStatus(command.getPositionStatus());
        dto.setStatus(command.getStatus());
        dto.setRbacData(toRbacDto(command.getRbacData()));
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
                .email(vo.getEmail())
                .emailMasked(vo.getEmail())
                .emailVerified(vo.getEmailVerified())
                .birthdate(vo.getBirthdate())
                .gender(vo.getGender())
                .phoneNumber(vo.getPhoneNumber())
                .phoneNumberMasked(vo.getPhoneNumber())
                .phoneNumberVerified(vo.getPhoneNumberVerified())
                .address(vo.getAddress())
                .avatar(vo.getAvatar())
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
                .email(vo.getEmail())
                .emailMasked(vo.getEmail())
                .emailVerified(vo.getEmailVerified())
                .birthdate(vo.getBirthdate())
                .gender(vo.getGender())
                .phoneNumber(vo.getPhoneNumber())
                .phoneNumberMasked(vo.getPhoneNumber())
                .phoneNumberVerified(vo.getPhoneNumberVerified())
                .address(vo.getAddress())
                .avatar(vo.getAvatar())
                .positionStatus(vo.getPositionStatus())
                .positionStatusName(vo.getPositionStatusName())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .organizationCount(vo.getOrganizationCount())
                .createdAt(vo.getCreatedAt())
                .customData(vo.getCustomData())
                .build();
    }

    // --- RBAC 转换辅助方法（服务端共享 BO -> 协议无关结果） ---

    private static RBACResult toRbacResult(RBACData data) {
        if (data == null) {
            return null;
        }
        return RBACResult.builder()
                .rbacModel(data.getRbacModel())
                .rbacModelName(data.getRbacModelName())
                .rbac0(toRbac0Result(data.getRbac0()))
                .rbac1(toRbac1Result(data.getRbac1()))
                .rbac2(toRbac2Result(data.getRbac2()))
                .build();
    }

    private static RBAC0Result toRbac0Result(RBAC0Data data) {
        if (data == null) {
            return null;
        }
        return RBAC0Result.builder()
                .organization(toOrganizationResult(data.getOrganization()))
                .enterprise(toEnterpriseResult(data.getEnterprise()))
                .roleList(toRoleResultList(data.getRoleList()))
                .stationList(toStationResultList(data.getStationList()))
                .build();
    }

    private static RBAC1Result toRbac1Result(RBAC1Data data) {
        if (data == null) {
            return null;
        }
        List<OrganizationRoleResult> orgList = data.getOrganizationList() == null
                ? Collections.emptyList()
                : data.getOrganizationList().stream()
                  .map(UserAdministrationOperationsDubboImpl::toOrganizationRoleResult)
                  .collect(Collectors.toList());
        return RBAC1Result.builder()
                .organizationList(orgList)
                .roleList(toRoleResultList(data.getRoleList()))
                .build();
    }

    private static RBAC2Result toRbac2Result(RBAC2Data data) {
        if (data == null) {
            return null;
        }
        return RBAC2Result.builder()
                .data(toOrganizationRoleStationResult(data.getData()))
                .dataList(data.getDataList() == null
                        ? Collections.emptyList()
                        : data.getDataList().stream()
                          .map(UserAdministrationOperationsDubboImpl::toOrganizationRoleStationResult)
                          .collect(Collectors.toList()))
                .build();
    }

    private static OrganizationRoleResult toOrganizationRoleResult(OrganizationRoleData data) {
        if (data == null) {
            return null;
        }
        return OrganizationRoleResult.builder()
                .id(data.getId())
                .type(data.getType())
                .typeName(data.getTypeName())
                .name(data.getName())
                .roleList(toRoleResultList(data.getRoleList()))
                .build();
    }

    private static OrganizationRoleStationResult toOrganizationRoleStationResult(OrganizationRoleStationData data) {
        if (data == null) {
            return null;
        }
        return OrganizationRoleStationResult.builder()
                .organization(toOrganizationResult(data.getOrganization()))
                .roleList(toRoleResultList(data.getRoleList()))
                .stationList(toStationResultList(data.getStationList()))
                .build();
    }

    private static OrganizationResult toOrganizationResult(OrganizationInfo info) {
        if (info == null) {
            return null;
        }
        return OrganizationResult.builder()
                .id(info.getId())
                .label(info.getLabel())
                .abbreviation(info.getAbbreviation())
                .organizationType(info.getOrganizationType())
                .organizationTypeName(info.getOrganizationTypeName())
                .parentId(info.getParentId())
                .parentName(info.getParentName())
                .sort(info.getSort())
                .status(info.getStatus())
                .describe(info.getDescribe())
                .createdBy(info.getCreatedBy())
                .createdAt(info.getCreatedAt())
                .updatedBy(info.getUpdatedBy())
                .updatedAt(info.getUpdatedAt())
                .customData(info.getCustomData())
                .build();
    }

    private static EnterpriseResult toEnterpriseResult(EnterpriseInfo info) {
        if (info == null) {
            return null;
        }
        return EnterpriseResult.builder()
                .id(info.getId())
                .socialCreditCode(info.getSocialCreditCode())
                .enterpriseName(info.getEnterpriseName())
                .enterpriseType(info.getEnterpriseType())
                .enterpriseTypeName(info.getEnterpriseTypeName())
                .enterpriseTags(info.getEnterpriseTags())
                .enterpriseTagsName(info.getEnterpriseTagsName())
                .mainRoles(info.getMainRoles())
                .unitProperty(info.getUnitProperty())
                .unitCategory(info.getUnitCategory())
                .industryType(info.getIndustryType())
                .officeAddress(info.getOfficeAddress())
                .provinceCode(info.getProvinceCode())
                .provinceName(info.getProvinceName())
                .cityCode(info.getCityCode())
                .cityName(info.getCityName())
                .areaCode(info.getAreaCode())
                .areaName(info.getAreaName())
                .registerAddress(info.getRegisterAddress())
                .legalPersonName(info.getLegalPersonName())
                .legalPersonIdNumber(info.getLegalPersonIdNumber())
                .legalPersonPhone(info.getLegalPersonPhone())
                .contactName(info.getContactName())
                .contactPhone(info.getContactPhone())
                .contactEmail(info.getContactEmail())
                .contactAddress(info.getContactAddress())
                .registeredCapital(info.getRegisteredCapital())
                .establishDate(info.getEstablishDate())
                .enterpriseBusinessScope(info.getEnterpriseBusinessScope())
                .enterpriseIntroduction(info.getEnterpriseIntroduction())
                .businessLicenseStartDate(info.getBusinessLicenseStartDate())
                .businessLicenseEndDate(info.getBusinessLicenseEndDate())
                .businessLicenseFile(info.getBusinessLicenseFile())
                .registerSource(info.getRegisterSource())
                .registerSourceName(info.getRegisterSourceName())
                .integrityScore(info.getIntegrityScore())
                .totalScore(info.getTotalScore())
                .status(info.getStatus())
                .statusName(info.getStatusName())
                .createdBy(info.getCreatedBy())
                .createdAt(info.getCreatedAt())
                .updatedBy(info.getUpdatedBy())
                .updatedAt(info.getUpdatedAt())
                .build();
    }

    private static List<RoleResult> toRoleResultList(List<RoleInfo> roleList) {
        if (roleList == null || roleList.isEmpty()) {
            return Collections.emptyList();
        }
        return roleList.stream()
                .map(UserAdministrationOperationsDubboImpl::toRoleResult)
                .collect(Collectors.toList());
    }

    private static RoleResult toRoleResult(RoleInfo info) {
        if (info == null) {
            return null;
        }
        return RoleResult.builder()
                .id(info.getId())
                .type(info.getType())
                .typeName(info.getTypeName())
                .code(info.getCode())
                .name(info.getName())
                .describe(info.getDescribe())
                .status(info.getStatus())
                .statusName(info.getStatusName())
                .editStatus(info.getEditStatus())
                .createdBy(info.getCreatedBy())
                .createdAt(info.getCreatedAt())
                .updatedBy(info.getUpdatedBy())
                .updatedAt(info.getUpdatedAt())
                .customData(info.getCustomData())
                .build();
    }

    private static List<StationResult> toStationResultList(List<StationInfo> stationList) {
        if (stationList == null || stationList.isEmpty()) {
            return Collections.emptyList();
        }
        return stationList.stream()
                .map(UserAdministrationOperationsDubboImpl::toStationResult)
                .collect(Collectors.toList());
    }

    private static StationResult toStationResult(StationInfo info) {
        if (info == null) {
            return null;
        }
        return StationResult.builder()
                .id(info.getId())
                .code(info.getCode())
                .name(info.getName())
                .describe(info.getDescribe())
                .status(info.getStatus())
                .statusName(info.getStatusName())
                .createdBy(info.getCreatedBy())
                .createdAt(info.getCreatedAt())
                .updatedBy(info.getUpdatedBy())
                .updatedAt(info.getUpdatedAt())
                .customData(info.getCustomData())
                .build();
    }
}
