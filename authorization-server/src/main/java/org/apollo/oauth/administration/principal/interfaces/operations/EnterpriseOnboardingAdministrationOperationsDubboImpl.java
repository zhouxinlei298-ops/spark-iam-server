package org.apollo.oauth.administration.principal.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.oauth.administration.principal.application.model.EnterpriseSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseUserRegisterDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseService;
import org.springframework.stereotype.Service;

import org.apollo.integration.admin.api.principal.onboarding.command.EnterpriseInitializationCommand;
import org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;

/**
 * 独立企业初始化适配器；复用原应用服务事务，不重复查询。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseOnboardingAdministrationOperationsDubboImpl implements EnterpriseOnboardingAdministrationOperations {
    private final EnterpriseService enterpriseService;

    @Override
    public EnterpriseRef onboardEnterprise(OnboardEnterpriseCommand command) {
        EnterpriseVO result = enterpriseService.registerEnterpriseUser(toRegisterDto(command));
        if (result == null) {
            return null;
        }
        return EnterpriseRef.builder().id(result.getId()).socialCreditCode(result.getSocialCreditCode())
                .enterpriseName(result.getEnterpriseName()).enterpriseType(result.getEnterpriseType())
                .enterpriseTypeName(result.getEnterpriseTypeName()).status(result.getStatus()).build();
    }

    private static EnterpriseUserRegisterDTO toRegisterDto(OnboardEnterpriseCommand command) {
        EnterpriseUserRegisterDTO dto = new EnterpriseUserRegisterDTO();
        dto.setEnterprise(toSaveDto(command.getEnterprise()));
        dto.setUserId(command.getUserId());
        dto.setUserName(command.getUserName());
        return dto;
    }

    private static EnterpriseSaveDTO toSaveDto(EnterpriseInitializationCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseSaveDTO dto = new EnterpriseSaveDTO();
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setEnterpriseType(command.getEnterpriseType());
        dto.setEnterpriseTags(command.getEnterpriseTags());
        dto.setMainRoles(command.getMainRoles());
        dto.setUnitProperty(command.getUnitProperty());
        dto.setUnitCategory(command.getUnitCategory());
        dto.setIndustryType(command.getIndustryType());
        dto.setOfficeAddress(command.getOfficeAddress());
        dto.setProvinceCode(command.getProvinceCode());
        dto.setCityCode(command.getCityCode());
        dto.setAreaCode(command.getAreaCode());
        dto.setRegisterAddress(command.getRegisterAddress());
        dto.setLegalPersonName(command.getLegalPersonName());
        dto.setLegalPersonIdNumber(command.getLegalPersonIdNumber());
        dto.setLegalPersonPhone(command.getLegalPersonPhone());
        dto.setContactName(command.getContactName());
        dto.setContactPhone(command.getContactPhone());
        dto.setContactEmail(command.getContactEmail());
        dto.setContactAddress(command.getContactAddress());
        dto.setRegisteredCapital(command.getRegisteredCapital());
        dto.setEstablishDate(command.getEstablishDate());
        dto.setEnterpriseBusinessScope(command.getEnterpriseBusinessScope());
        dto.setEnterpriseIntroduction(command.getEnterpriseIntroduction());
        dto.setBusinessLicenseStartDate(command.getBusinessLicenseStartDate());
        dto.setBusinessLicenseEndDate(command.getBusinessLicenseEndDate());
        dto.setBusinessLicenseFile(command.getBusinessLicenseFile());
        dto.setRegisterSource(command.getRegisterSource());
        dto.setIntegrityScore(command.getIntegrityScore());
        dto.setTotalScore(command.getTotalScore());
        return dto;
    }
}
