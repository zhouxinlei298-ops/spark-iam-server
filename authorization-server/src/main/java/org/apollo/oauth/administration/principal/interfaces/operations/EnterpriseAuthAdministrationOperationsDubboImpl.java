package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthActionResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseAuthPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseAuthVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseAuthService;
import org.springframework.stereotype.Service;

/**
 * 企业认证管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseAuthAdministrationOperationsDubboImpl implements EnterpriseAuthAdministrationOperations {

    private final EnterpriseAuthService enterpriseAuthService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseAuthResult> pageEnterpriseAuths(EnterpriseAuthPageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        EnterpriseAuthDTO dto = toDto(query);
        Page<EnterpriseAuthVO> voPage = enterpriseAuthService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<EnterpriseAuthResult> records = voPage.getRecords().stream()
                .map(EnterpriseAuthAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthById(Long id) {
        return toResult(enterpriseAuthService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthBySocialCode(String socialCode) {
        return toResult(enterpriseAuthService.getBySocialCode(socialCode));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListBySocialCode(String socialCode) {
        List<EnterpriseAuthVO> vos = enterpriseAuthService.getEnterpriseAuthListBySocialCode(socialCode);
        return vos.stream().map(EnterpriseAuthAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthResult getEnterpriseAuthByUserId(Long userId) {
        return toResult(enterpriseAuthService.getByUserId(userId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseAuthResult> getEnterpriseAuthListByUserId(Long userId) {
        List<EnterpriseAuthVO> vos = enterpriseAuthService.getEnterpriseAuthListByUserId(userId);
        return vos.stream().map(EnterpriseAuthAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthActionResult saveEnterpriseAuth(EnterpriseAuthSaveCommand command) {
        return EnterpriseAuthActionResult.of(enterpriseAuthService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseAuthActionResult updateEnterpriseAuth(EnterpriseAuthUpdateCommand command) {
        return EnterpriseAuthActionResult.of(enterpriseAuthService.updateById(toUpdateDto(command)));
    }

    // --- 转换辅助方法 ---

    private static EnterpriseAuthDTO toDto(EnterpriseAuthPageQuery query) {
        EnterpriseAuthDTO dto = new EnterpriseAuthDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setEnterpriseType(query.getEnterpriseType());
        dto.setAuthType(query.getAuthType());
        dto.setProvinceCode(query.getProvinceCode());
        dto.setCityCode(query.getCityCode());
        dto.setAreaCode(query.getAreaCode());
        dto.setRegisterAddress(query.getRegisterAddress());
        dto.setLegalPersonName(query.getLegalPersonName());
        dto.setEstablishDate(query.getEstablishDate());
        dto.setBusinessLicenseFile(query.getBusinessLicenseFile());
        dto.setApplyUserName(query.getApplyUserName());
        dto.setApplyUserPhone(query.getApplyUserPhone());
        dto.setUserId(query.getUserId());
        dto.setName(query.getName());
        dto.setApplyPass(query.getApplyPass());
        dto.setApplyResult(query.getApplyResult());
        dto.setApplyFailReason(query.getApplyFailReason());
        dto.setPassTime(query.getPassTime());
        dto.setUpdatedAt(query.getUpdatedAt());
        dto.setUpdatedBy(query.getUpdatedBy());
        return dto;
    }

    private static EnterpriseAuthSaveDTO toSaveDto(EnterpriseAuthSaveCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseAuthSaveDTO dto = new EnterpriseAuthSaveDTO();
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setEnterpriseType(command.getEnterpriseType());
        dto.setAuthType(command.getAuthType());
        dto.setProvinceCode(command.getProvinceCode());
        dto.setCityCode(command.getCityCode());
        dto.setAreaCode(command.getAreaCode());
        dto.setRegisterAddress(command.getRegisterAddress());
        dto.setLegalPersonName(command.getLegalPersonName());
        dto.setEstablishDate(command.getEstablishDate());
        dto.setBusinessLicenseFile(command.getBusinessLicenseFile());
        dto.setAgentAuthorizationFile(command.getAgentAuthorizationFile());
        dto.setApplyUserName(command.getApplyUserName());
        dto.setApplyUserPhone(command.getApplyUserPhone());
        dto.setUserId(command.getUserId());
        dto.setUsername(command.getUsername());
        dto.setName(command.getName());
        dto.setApplyPass(command.getApplyPass());
        dto.setApplyResult(command.getApplyResult());
        dto.setPassTime(command.getPassTime());
        return dto;
    }

    private static EnterpriseAuthUpdateDTO toUpdateDto(EnterpriseAuthUpdateCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseAuthUpdateDTO dto = new EnterpriseAuthUpdateDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setEnterpriseType(command.getEnterpriseType());
        dto.setAuthType(command.getAuthType());
        dto.setProvinceCode(command.getProvinceCode());
        dto.setCityCode(command.getCityCode());
        dto.setAreaCode(command.getAreaCode());
        dto.setRegisterAddress(command.getRegisterAddress());
        dto.setLegalPersonName(command.getLegalPersonName());
        dto.setEstablishDate(command.getEstablishDate());
        dto.setBusinessLicenseFile(command.getBusinessLicenseFile());
        dto.setAgentAuthorizationFile(command.getAgentAuthorizationFile());
        dto.setApplyUserName(command.getApplyUserName());
        dto.setApplyUserPhone(command.getApplyUserPhone());
        dto.setUserId(command.getUserId());
        dto.setName(command.getName());
        dto.setApplyPass(command.getApplyPass());
        dto.setApplyResult(command.getApplyResult());
        dto.setApplyFailReason(command.getApplyFailReason());
        dto.setPassTime(command.getPassTime());
        return dto;
    }

    private static EnterpriseAuthResult toResult(EnterpriseAuthVO vo) {
        if (vo == null) {
            return null;
        }
        return EnterpriseAuthResult.builder()
                .id(vo.getId())
                .socialCreditCode(vo.getSocialCreditCode())
                .enterpriseName(vo.getEnterpriseName())
                .enterpriseType(vo.getEnterpriseType())
                .enterpriseTypeName(vo.getEnterpriseTypeName())
                .authType(vo.getAuthType())
                .authTypeName(vo.getAuthTypeName())
                .provinceCode(vo.getProvinceCode())
                .provinceCodeName(vo.getProvinceCodeName())
                .cityCode(vo.getCityCode())
                .cityCodeName(vo.getCityCodeName())
                .areaCode(vo.getAreaCode())
                .areaCodeName(vo.getAreaCodeName())
                .registerAddress(vo.getRegisterAddress())
                .legalPersonName(vo.getLegalPersonName())
                .establishDate(vo.getEstablishDate())
                .businessLicenseFile(vo.getBusinessLicenseFile())
                .agentAuthorizationFile(vo.getAgentAuthorizationFile())
                .applyUserName(vo.getApplyUserName())
                .applyUserPhone(vo.getApplyUserPhone())
                .userId(vo.getUserId())
                .username(vo.getUsername())
                .name(vo.getName())
                .applyPass(vo.getApplyPass())
                .applyResult(vo.getApplyResult())
                .applyResultName(vo.getApplyResultName())
                .applyFailReason(vo.getApplyFailReason())
                .passTime(vo.getPassTime())
                .createdAt(vo.getCreatedAt())
                .createdBy(vo.getCreatedBy())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .build();
    }
}
