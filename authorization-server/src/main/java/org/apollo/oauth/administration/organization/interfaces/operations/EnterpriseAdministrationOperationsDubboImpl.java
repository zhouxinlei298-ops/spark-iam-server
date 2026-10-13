package org.apollo.oauth.administration.organization.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAndQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterprisePageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUpdateCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUserRegisterCommand;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseAndQualificationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseUserRegisterDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseService;
import org.springframework.stereotype.Service;

/**
 * 企业管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseAdministrationOperationsDubboImpl implements EnterpriseAdministrationOperations {

    private final EnterpriseService enterpriseService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseResult> pageEnterprises(EnterprisePageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        EnterpriseDTO dto = toDto(query);
        Page<EnterpriseVO> voPage = enterpriseService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<EnterpriseResult> records = voPage.getRecords().stream()
                .map(EnterpriseAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseResult> listEnterprises(EnterpriseQuery query) {
        EnterpriseDTO dto = toDto(query);
        List<EnterpriseVO> vos = enterpriseService.list(dto);
        return vos.stream().map(EnterpriseAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseById(Long id) {
        return toResult(enterpriseService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult getEnterpriseByCode(String socialCreditCode) {
        return toResult(enterpriseService.getByCode(socialCreditCode));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterprise(EnterpriseSaveCommand command) {
        return enterpriseService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterprise(EnterpriseUpdateCommand command) {
        return enterpriseService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean registerEnterprise(EnterpriseSaveCommand command) {
        return enterpriseService.registerEnterprise(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> enterpriseUserList(EnterpriseQuery query) {
        EnterpriseDTO dto = toDto(query);
        List<UserVO> userVos = enterpriseService.enterpriseUserList(dto);
        return userVos.stream().map(EnterpriseAdministrationOperationsDubboImpl::toUserResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseResult registerEnterpriseUser(EnterpriseUserRegisterCommand command) {
        EnterpriseUserRegisterDTO dto = toRegisterDto(command);
        return toResult(enterpriseService.registerEnterpriseUser(dto));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return true;
        }
        List<EnterpriseAndQualificationSaveDTO> dtos = commands.stream()
                .map(EnterpriseAdministrationOperationsDubboImpl::toAndQualificationDto)
                .collect(Collectors.toList());
        enterpriseService.saveEnterpriseAndQualificationBatch(dtos);
        return true;
    }

    // --- 转换辅助方法 ---

    private static EnterpriseDTO toDto(EnterprisePageQuery query) {
        EnterpriseDTO dto = new EnterpriseDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setSocialCreditCodeList(query.getSocialCreditCodeList());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setEnterpriseType(query.getEnterpriseType());
        dto.setEnterpriseTags(query.getEnterpriseTags());
        dto.setMainRoles(query.getMainRoles());
        dto.setUnitProperty(query.getUnitProperty());
        dto.setUnitCategory(query.getUnitCategory());
        dto.setIndustryType(query.getIndustryType());
        dto.setOfficeAddress(query.getOfficeAddress());
        dto.setProvinceCode(query.getProvinceCode());
        dto.setCityCode(query.getCityCode());
        dto.setAreaCode(query.getAreaCode());
        dto.setRegisterAddress(query.getRegisterAddress());
        dto.setLegalPersonName(query.getLegalPersonName());
        dto.setLegalPersonIdNumber(query.getLegalPersonIdNumber());
        dto.setLegalPersonPhone(query.getLegalPersonPhone());
        dto.setContactName(query.getContactName());
        dto.setContactPhone(query.getContactPhone());
        dto.setContactEmail(query.getContactEmail());
        dto.setContactAddress(query.getContactAddress());
        dto.setRegisteredCapital(query.getRegisteredCapital());
        dto.setEstablishDate(query.getEstablishDate());
        dto.setEnterpriseBusinessScope(query.getEnterpriseBusinessScope());
        dto.setEnterpriseIntroduction(query.getEnterpriseIntroduction());
        dto.setBusinessLicenseStartDate(query.getBusinessLicenseStartDate());
        dto.setBusinessLicenseEndDate(query.getBusinessLicenseEndDate());
        dto.setBusinessLicenseFile(query.getBusinessLicenseFile());
        dto.setIntegrityScore(query.getIntegrityScore());
        dto.setTotalScore(query.getTotalScore());
        dto.setIntegrityScoreStart(query.getIntegrityScoreStart());
        dto.setIntegrityScoreEnd(query.getIntegrityScoreEnd());
        dto.setRegisterSource(query.getRegisterSource());
        dto.setQueryDate(query.getQueryDate());
        return dto;
    }

    private static EnterpriseDTO toDto(EnterpriseQuery query) {
        EnterpriseDTO dto = new EnterpriseDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setSocialCreditCodeList(query.getSocialCreditCodeList());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setEnterpriseType(query.getEnterpriseType());
        dto.setEnterpriseTags(query.getEnterpriseTags());
        dto.setMainRoles(query.getMainRoles());
        dto.setUnitProperty(query.getUnitProperty());
        dto.setUnitCategory(query.getUnitCategory());
        dto.setIndustryType(query.getIndustryType());
        dto.setOfficeAddress(query.getOfficeAddress());
        dto.setProvinceCode(query.getProvinceCode());
        dto.setCityCode(query.getCityCode());
        dto.setAreaCode(query.getAreaCode());
        dto.setRegisterAddress(query.getRegisterAddress());
        dto.setLegalPersonName(query.getLegalPersonName());
        dto.setLegalPersonIdNumber(query.getLegalPersonIdNumber());
        dto.setLegalPersonPhone(query.getLegalPersonPhone());
        dto.setContactName(query.getContactName());
        dto.setContactPhone(query.getContactPhone());
        dto.setContactEmail(query.getContactEmail());
        dto.setContactAddress(query.getContactAddress());
        dto.setRegisteredCapital(query.getRegisteredCapital());
        dto.setEstablishDate(query.getEstablishDate());
        dto.setEnterpriseBusinessScope(query.getEnterpriseBusinessScope());
        dto.setEnterpriseIntroduction(query.getEnterpriseIntroduction());
        dto.setBusinessLicenseStartDate(query.getBusinessLicenseStartDate());
        dto.setBusinessLicenseEndDate(query.getBusinessLicenseEndDate());
        dto.setBusinessLicenseFile(query.getBusinessLicenseFile());
        dto.setIntegrityScore(query.getIntegrityScore());
        dto.setTotalScore(query.getTotalScore());
        dto.setIntegrityScoreStart(query.getIntegrityScoreStart());
        dto.setIntegrityScoreEnd(query.getIntegrityScoreEnd());
        dto.setRegisterSource(query.getRegisterSource());
        dto.setQueryDate(query.getQueryDate());
        return dto;
    }

    private static EnterpriseSaveDTO toSaveDto(EnterpriseSaveCommand command) {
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

    private static EnterpriseUpdateDTO toUpdateDto(EnterpriseUpdateCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseUpdateDTO dto = new EnterpriseUpdateDTO();
        dto.setId(command.getId());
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
        dto.setStatus(command.getStatus());
        dto.setRoleChange(command.getRoleChange());
        return dto;
    }

    private static EnterpriseUserRegisterDTO toRegisterDto(EnterpriseUserRegisterCommand command) {
        EnterpriseUserRegisterDTO dto = new EnterpriseUserRegisterDTO();
        dto.setEnterprise(toSaveDto(command.getEnterprise()));
        dto.setUserId(command.getUserId());
        dto.setUserName(command.getUserName());
        return dto;
    }

    private static EnterpriseAndQualificationSaveDTO toAndQualificationDto(EnterpriseAndQualificationSaveCommand command) {
        EnterpriseAndQualificationSaveDTO dto = new EnterpriseAndQualificationSaveDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setOfficeAddress(command.getOfficeAddress());
        dto.setProvinceCode(command.getProvinceCode());
        dto.setProvinceName(command.getProvinceName());
        dto.setCityCode(command.getCityCode());
        dto.setCityName(command.getCityName());
        dto.setAreaCode(command.getAreaCode());
        dto.setAreaName(command.getAreaName());
        dto.setQualificationCollection(command.getQualificationCollection());
        dto.setRegisterAddress(command.getRegisterAddress());
        dto.setRegisterAreaName(command.getRegisterAreaName());
        dto.setLegalPersonName(command.getLegalPersonName());
        dto.setLegalPersonIdNumber(command.getLegalPersonIdNumber());
        dto.setLegalPersonPhone(command.getLegalPersonPhone());
        dto.setContactName(command.getContactName());
        dto.setContactPhone(command.getContactPhone());
        dto.setContactEmail(command.getContactEmail());
        dto.setRegisteredCapital(command.getRegisteredCapital());
        dto.setEstablishDate(command.getEstablishDate());
        dto.setBusinessLicenseStartDate(command.getBusinessLicenseStartDate());
        dto.setBusinessLicenseEndDate(command.getBusinessLicenseEndDate());
        dto.setBusinessLicense(command.getBusinessLicense());
        dto.setEnterpriseBusinessScope(command.getEnterpriseBusinessScope());
        dto.setEnterpriseIntroduction(command.getEnterpriseIntroduction());
        dto.setEnterpriseRansactionType(command.getEnterpriseRansactionType());
        dto.setRegisterSource(command.getRegisterSource());
        dto.setEnterpriseIntegerroduction(command.getEnterpriseIntegerroduction());
        dto.setEnterpriseQualificationArray(command.getEnterpriseQualificationArray());
        dto.setMainRoles(command.getMainRoles());
        dto.setUnitProperty(command.getUnitProperty());
        dto.setUnitCategory(command.getUnitCategory());
        dto.setContactAddress(command.getContactAddress());
        dto.setBusinessLicenseFile(command.getBusinessLicenseFile());
        return dto;
    }

    private static EnterpriseResult toResult(EnterpriseVO vo) {
        if (vo == null) {
            return null;
        }
        return EnterpriseResult.builder()
                .id(vo.getId())
                .socialCreditCode(vo.getSocialCreditCode())
                .enterpriseName(vo.getEnterpriseName())
                .enterpriseType(vo.getEnterpriseType())
                .enterpriseTypeName(vo.getEnterpriseTypeName())
                .enterpriseTags(vo.getEnterpriseTags())
                .enterpriseTagsName(vo.getEnterpriseTagsName())
                .mainRoles(vo.getMainRoles())
                .unitProperty(vo.getUnitProperty())
                .unitCategory(vo.getUnitCategory())
                .industryType(vo.getIndustryType())
                .officeAddress(vo.getOfficeAddress())
                .provinceCode(vo.getProvinceCode())
                .provinceName(vo.getProvinceName())
                .cityCode(vo.getCityCode())
                .cityName(vo.getCityName())
                .areaCode(vo.getAreaCode())
                .areaName(vo.getAreaName())
                .registerAreaName(vo.getRegisterAreaName())
                .registerAddress(vo.getRegisterAddress())
                .legalPersonName(vo.getLegalPersonName())
                .legalPersonIdNumber(vo.getLegalPersonIdNumber())
                .legalPersonIdNumberMasked(vo.getLegalPersonIdNumber())
                .legalPersonPhone(vo.getLegalPersonPhone())
                .legalPersonPhoneMasked(vo.getLegalPersonPhone())
                .contactName(vo.getContactName())
                .contactPhone(vo.getContactPhone())
                .contactPhoneMasked(vo.getContactPhone())
                .contactEmail(vo.getContactEmail())
                .contactEmailMasked(vo.getContactEmail())
                .contactAddress(vo.getContactAddress())
                .registeredCapital(vo.getRegisteredCapital())
                .establishDate(vo.getEstablishDate())
                .enterpriseBusinessScope(vo.getEnterpriseBusinessScope())
                .enterpriseIntroduction(vo.getEnterpriseIntroduction())
                .businessLicenseStartDate(vo.getBusinessLicenseStartDate())
                .businessLicenseEndDate(vo.getBusinessLicenseEndDate())
                .businessLicenseFile(vo.getBusinessLicenseFile())
                .registerSource(vo.getRegisterSource())
                .registerSourceName(vo.getRegisterSourceName())
                .integrityScore(vo.getIntegrityScore())
                .totalScore(vo.getTotalScore())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .createdBy(vo.getCreatedBy())
                .createdAt(vo.getCreatedAt())
                .updatedBy(vo.getUpdatedBy())
                .updatedAt(vo.getUpdatedAt())
                .build();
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
                .build();
    }
}
