package org.apollo.oauth.administration.organization.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSubjectAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSubjectResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSubjectSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSubjectUpdateCommand;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectSaveDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.EnterpriseSubjectVO;
import org.apollo.oauth.administration.organization.application.service.EnterpriseSubjectService;
import org.springframework.stereotype.Service;

/**
 * 企业主体管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseSubjectAdministrationOperationsDubboImpl implements EnterpriseSubjectAdministrationOperations {

    private final EnterpriseSubjectService enterpriseSubjectService;

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectById(Long id) {
        return toResult(enterpriseSubjectService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseSubjectResult getEnterpriseSubjectByCode(String socialCreditCode) {
        return toResult(enterpriseSubjectService.getByCode(socialCreditCode));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveEnterpriseSubject(EnterpriseSubjectSaveCommand command) {
        return enterpriseSubjectService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean updateEnterpriseSubject(EnterpriseSubjectUpdateCommand command) {
        return enterpriseSubjectService.updateById(toUpdateDto(command));
    }

    // --- 转换辅助方法 ---

    private static EnterpriseSubjectSaveDTO toSaveDto(EnterpriseSubjectSaveCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseSubjectSaveDTO dto = new EnterpriseSubjectSaveDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setOpenBankAccount(command.getOpenBankAccount());
        dto.setOpenBankAccountName(command.getOpenBankAccountName());
        dto.setOpenBankName(command.getOpenBankName());
        dto.setScanFile(command.getScanFile());
        dto.setUpdatedAt(command.getUpdatedAt());
        dto.setUpdatedBy(command.getUpdatedBy());
        return dto;
    }

    private static EnterpriseSubjectUpdateDTO toUpdateDto(EnterpriseSubjectUpdateCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseSubjectUpdateDTO dto = new EnterpriseSubjectUpdateDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setOpenBankAccount(command.getOpenBankAccount());
        dto.setOpenBankAccountName(command.getOpenBankAccountName());
        dto.setOpenBankName(command.getOpenBankName());
        dto.setScanFile(command.getScanFile());
        dto.setUpdatedAt(command.getUpdatedAt());
        dto.setUpdatedBy(command.getUpdatedBy());
        return dto;
    }

    private static EnterpriseSubjectResult toResult(EnterpriseSubjectVO vo) {
        if (vo == null) {
            return null;
        }
        return EnterpriseSubjectResult.builder()
                .id(vo.getId())
                .socialCreditCode(vo.getSocialCreditCode())
                .enterpriseName(vo.getEnterpriseName())
                .openBankAccount(vo.getOpenBankAccount())
                .openBankAccountName(vo.getOpenBankAccountName())
                .openBankName(vo.getOpenBankName())
                .scanFile(vo.getScanFile())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .build();
    }
}
