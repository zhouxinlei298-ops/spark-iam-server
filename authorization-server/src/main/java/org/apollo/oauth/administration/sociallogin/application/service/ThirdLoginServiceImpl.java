package org.apollo.oauth.administration.sociallogin.application.service;

import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.access.infrastructure.entity.Role;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.apollo.oauth.administration.api.identity.UserSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationSaveCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserSaveCommand;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;
import org.apollo.oauth.administration.organization.application.service.OrganizationService;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.shared.domain.constant.enums.ApolloExtensionOAuth2Grant;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserBindingDTO;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserBindingRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.apollo.oauth.iam.authentication.application.service.LoginAuditApplicationService;
import org.apollo.oauth.iam.federation.social.login.application.service.ApolloTokenIssuerService;
import org.apollo.oauth.iam.federation.social.login.application.service.ThirdLoginService;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 第三方登录服务实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ThirdLoginServiceImpl implements ThirdLoginService {

    private static final String AUTHENTICATED = "AUTHENTICATED";
    private static final OAuth2Grant THIRD_LOGIN_GRANT = ApolloExtensionOAuth2Grant.EXTENSION_THIRD_LOGIN.grantType();

    private final ThirdLoginUserRepository thirdLoginUserRepository;
    private final ThirdLoginUserBindingRepository thirdLoginUserBindingRepository;
    private final UserRepository userRepository;
    private final OrganizationService organizationService;
    private final RoleRepository roleRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final ApolloTokenIssuerService tokenIssuerService;
    private final ProtectionTransactionOperations protectionTransactionOperations;
    private final LoginAuditApplicationService loginAuditApplicationService;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public ThirdLoginApplicationResult save(ThirdLoginApplicationCommand request) {
        validate(request);
        User user = saveUser(request.getTenantId(), request.getUser());
        saveOrganizationBinding(user.getId(), request.getOrganization());
        saveEnterpriseBinding(request.getTenantId(), user.getId(), request.getEnterprise());
        saveThirdLoginUser(request.getTenantId(), request.getThirdLoginUser());

        TokenEndpointResponse token = issueToken(request.getAppId(), user);
        loginAuditApplicationService.recordThirdLoginSuccess(user.getId(), request.getTenantId());
        return authenticated(user, token);
    }

    private void validate(ThirdLoginApplicationCommand request) {
        ArgumentAssert.notNull(request, "第三方登录注册快照不能为空");
        ArgumentAssert.notEmpty(request.getTenantId(), "注册租户不能为空");
        ArgumentAssert.notEmpty(request.getAppId(), "第三方登录未绑定应用，登录失败");
        ArgumentAssert.notNull(request.getUser(), "本地用户注册数据不能为空");
        ArgumentAssert.notNull(request.getThirdLoginUser(), "三方登录用户数据不能为空");
        ThirdLoginUserSaveCommand thirdLoginUser = request.getThirdLoginUser();
        ArgumentAssert.notEmpty(thirdLoginUser.getPlatform(), "第三方平台不能为空");
        ArgumentAssert.notEmpty(thirdLoginUser.getUuid(), "第三方用户标识不能为空");
        ArgumentAssert.notEmpty(thirdLoginUser.getBindings(), "三方登录绑定数据不能为空");
    }

    private User saveUser(String tenantId, ThirdLoginApplicationCommand.UserRegistration registration) {
        UserSaveCommand command = registration.getProfile();
        ArgumentAssert.notNull(command, "本地用户资料不能为空");
        ArgumentAssert.notEmpty(command.getUsername(), "本地用户账号不能为空");

        User current = registration.getId() == null
                ? userRepository.getByTenantIdAndUsername(tenantId, command.getUsername())
                : userRepository.getById(registration.getId());
        if (current != null) {
            refreshUserProfileIfNeeded(current, command, registration);
            return current;
        }

        User user = new User();
        user.setId(registration.getId() == null ? IdUtil.getSnowflakeNextId() : registration.getId());
        user.setUserCode(StringUtils.defaultIfBlank(registration.getUserCode(), IdUtil.fastSimpleUUID()));
        user.setUserType(command.getUserType());
        user.setRbacModel(command.getRbacModel());
        user.setUsername(command.getUsername());
        user.setName(command.getName());
        user.setNickname(command.getNickname());
        user.setPassword(Boolean.TRUE.equals(registration.getPasswordEncoded())
                ? command.getPassword() : PasswordUtils.encodePassword(command.getPassword()));
        user.setPhoneNumber(command.getPhoneNumber());
        user.setStatus(command.getStatus());
        user.setCreatedBy(0L);
        user.setUpdatedBy(0L);
        user.setTenantId(tenantId).setVersion(0);
        protectionTransactionOperations.save(user, tenantId, user.getId(), commandResult -> {
            if (!userRepository.save(user)) {
                throw new IllegalStateException("三方登录用户保存失败");
            }
            return Boolean.TRUE;
        });
        return user;
    }

    private void refreshUserProfileIfNeeded(User current,
                                            UserSaveCommand command,
                                            ThirdLoginApplicationCommand.UserRegistration registration) {
        if (!Boolean.TRUE.equals(registration.getUpdateProfile())) {
            return;
        }
        User update = new User();
        update.setId(current.getId());
        update.setName(command.getName());
        update.setNickname(command.getNickname());
        update.setPhoneNumber(command.getPhoneNumber());
        userRepository.updateById(update);
        current.setName(command.getName());
        current.setNickname(command.getNickname());
        current.setPhoneNumber(command.getPhoneNumber());
    }

    private void saveOrganizationBinding(Long userId, ThirdLoginApplicationCommand.OrganizationBinding binding) {
        if (binding == null) {
            return;
        }
        Long organizationId = binding.getOrganizationId();
        if (organizationId == null) {
            ArgumentAssert.notNull(binding.getOrganization(), "组织注册数据不能为空");
            organizationId = organizationService.save(toOrganizationSaveDto(binding.getOrganization()));
        }
        ArgumentAssert.notNull(binding.getRoleId(), "组织角色不能为空");
        Role role = roleRepository.getById(binding.getRoleId());
        ArgumentAssert.notNull(role, "组织角色不存在");

        long relationCount = userRoleRelationRepository.count(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getUserId, userId)
                .eq(UserRoleRelation::getOrganizationId, organizationId));
        if (relationCount > 0) {
            return;
        }
        UserRoleRelation relation = new UserRoleRelation();
        relation.setUserId(userId);
        relation.setOrganizationId(organizationId);
        relation.setRelationType(RelationTypeEnum.ROLE.getCode());
        relation.setRelationId(String.valueOf(role.getId()));
        userRoleRelationRepository.save(relation);
    }

    private OrganizationSaveDTO toOrganizationSaveDto(OrganizationSaveCommand command) {
        OrganizationSaveDTO dto = new OrganizationSaveDTO();
        dto.setOrganizationType(command.getOrganizationType());
        dto.setOrganizationTypeName(command.getOrganizationTypeName());
        dto.setLabel(command.getLabel());
        dto.setAbbreviation(command.getAbbreviation());
        dto.setParentId(command.getParentId());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setCheckLabel(command.getCheckLabel());
        JSONObject customData = new JSONObject();
        if (command.getCustomData() != null) {
            customData.putAll(command.getCustomData());
        }
        dto.setCustomData(customData);
        return dto;
    }

    private void saveEnterpriseBinding(String tenantId, Long userId, EnterpriseSaveCommand command) {
        if (command == null) {
            return;
        }
        ArgumentAssert.notEmpty(command.getSocialCreditCode(), "法人统一社会信用代码不能为空");
        Enterprise enterprise = enterpriseRepository.getBySocialCreditCode(command.getSocialCreditCode());
        boolean exists = enterprise != null;
        if (!exists) {
            enterprise = new Enterprise();
            enterprise.setId(IdUtil.getSnowflakeNextId());
            enterprise.setTenantId(tenantId);
        }
        applyEnterpriseCommand(enterprise, command);
        if (exists) {
            updateProtectedEnterprise(enterprise);
        } else {
            saveProtectedEnterprise(enterprise);
        }
        replaceEnterpriseRelation(userId, command.getSocialCreditCode());
    }

    private void applyEnterpriseCommand(Enterprise enterprise, EnterpriseSaveCommand command) {
        enterprise.setSocialCreditCode(command.getSocialCreditCode());
        enterprise.setEnterpriseName(command.getEnterpriseName());
        enterprise.setEnterpriseType(command.getEnterpriseType());
        enterprise.setRegisterAddress(command.getRegisterAddress());
        enterprise.setProvinceCode(command.getProvinceCode());
        enterprise.setProvinceName(command.getProvinceName());
        enterprise.setCityCode(command.getCityCode());
        enterprise.setCityName(command.getCityName());
        enterprise.setAreaCode(command.getAreaCode());
        enterprise.setAreaName(command.getAreaName());
        enterprise.setLegalPersonName(command.getLegalPersonName());
        enterprise.setContactName(command.getContactName());
        enterprise.setContactPhone(command.getContactPhone());
        enterprise.setEnterpriseBusinessScope(command.getEnterpriseBusinessScope());
        if (command.getRegisterSource() != null) {
            enterprise.setRegisterSource(command.getRegisterSource());
            enterprise.setRegisterSourceName("浙里办");
        }
        enterprise.setStatus(Boolean.TRUE);
    }

    private void saveProtectedEnterprise(Enterprise enterprise) {
        protectionTransactionOperations.save(enterprise, enterprise.getTenantId(), enterprise.getId(), command -> {
            if (!enterpriseRepository.save(enterprise)) {
                throw new IllegalStateException("三方登录企业保存失败");
            }
            return Boolean.TRUE;
        });
    }

    private void updateProtectedEnterprise(Enterprise enterprise) {
        enterprise.setLegalPersonIdNumber(null).setLegalPersonPhone(null).setContactEmail(null);
        protectionTransactionOperations.update(enterprise, enterprise.getTenantId(), enterprise.getId(),
                Collections.emptySet(), command -> {
                    if (!enterpriseRepository.updateById(enterprise)) {
                        throw new IllegalStateException("三方登录企业更新失败");
                    }
                    return Boolean.TRUE;
                });
    }

    private void replaceEnterpriseRelation(Long userId, String socialCreditCode) {
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getUserId, userId)
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ENTERPRISE.getCode()));
        UserRoleRelation relation = new UserRoleRelation();
        relation.setUserId(userId);
        relation.setOrganizationId(0L);
        relation.setRelationType(RelationTypeEnum.ENTERPRISE.getCode());
        relation.setRelationId(socialCreditCode);
        userRoleRelationRepository.save(relation);
    }

    private void saveThirdLoginUser(String tenantId, ThirdLoginUserSaveCommand command) {
        ThirdLoginUser entity = command.getId() == null
                ? thirdLoginUserRepository.getByPlatformAndUuid(command.getPlatform(), command.getUuid())
                : thirdLoginUserRepository.getById(command.getId());
        boolean exists = entity != null;
        if (!exists) {
            entity = new ThirdLoginUser();
            entity.setId(command.getId());
        }
        entity.setTenantId(tenantId);
        entity.setPlatform(command.getPlatform());
        entity.setUuid(command.getUuid());
        entity.setUserName(command.getUserName());
        entity.setNickName(command.getNickName());
        entity.setMobile(command.getMobile());
        entity.setGender(command.getGender());
        entity.setAvatar(command.getAvatar());
        entity.setLocation(command.getLocation());
        entity.setEmail(command.getEmail());
        entity.setAdditional(command.getAdditional());
        entity.setActiveStatus(command.getActiveStatus());
        entity.setStatus(command.getStatus());
        entity.setAccount(command.getAccount());
        entity.setUserType(command.getUserType());
        entity.setEmployeeCode(command.getEmployeeCode());
        entity.setIdType(command.getIdType());
        entity.setIdNum(command.getIdNum());
        entity.setCompanyName(command.getCompanyName());
        entity.setCreditCode(command.getCreditCode());
        entity.setAttnName(command.getAttnName());
        entity.setAttnPhone(command.getAttnPhone());
        entity.setLegalPerson(command.getLegalPerson());
        entity.setCompanyType(command.getCompanyType());

        if (exists) {
            thirdLoginUserRepository.updateById(entity);
        } else {
            thirdLoginUserRepository.save(entity);
        }
        thirdLoginUserBindingRepository.replaceBindings(entity.getId(), bindingModels(command));
    }

    private List<ThirdLoginUserBindingDTO> bindingModels(ThirdLoginUserSaveCommand command) {
        List<ThirdLoginUserBindingDTO> bindings = new ArrayList<>();
        for (org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserBinding binding
                : command.getBindings()) {
            if (binding != null) {
                bindings.add(new ThirdLoginUserBindingDTO()
                        .setCallbackId(binding.getCallbackId())
                        .setUserId(binding.getUserId()));
            }
        }
        return bindings;
    }

    private TokenEndpointResponse issueToken(String appId, User user) {
        ArgumentAssert.isTrue(Boolean.TRUE.equals(user.getStatus()), "用户已禁用");
        return tokenIssuerService.issueToken(appId, String.valueOf(user.getId()),
                THIRD_LOGIN_GRANT, "三方登录未绑定有效应用，登录失败");
    }

    private ThirdLoginApplicationResult authenticated(User user, TokenEndpointResponse token) {
        return ThirdLoginApplicationResult.builder()
                .status(AUTHENTICATED)
                .accessToken(token.accessToken())
                .refreshToken(token.refreshToken())
                .tokenType(token.tokenType())
                .expiresIn((int) Math.max(0, Duration.between(Instant.now(), token.expiresAt()).getSeconds()))
                .scope(StringUtils.join(token.scopes(), ' '))
                .idToken(token.idToken())
                .userId(String.valueOf(user.getId()))
                .username(user.getUsername())
                .userCode(user.getUserCode())
                .userType(user.getUserType())
                .userTypeName(user.getUserTypeName())
                .name(user.getName())
                .nickname(user.getNickname())
                .email(user.getEmail())
                .phoneNumber(user.getPhoneNumber())
                .enabled(user.getStatus())
                .build();
    }

}
