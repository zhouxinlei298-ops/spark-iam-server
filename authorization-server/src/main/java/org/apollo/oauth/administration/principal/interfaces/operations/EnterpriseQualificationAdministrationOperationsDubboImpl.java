package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationActionResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationUpdateDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseQualificationVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseQualificationService;
import org.springframework.stereotype.Service;

/**
 * 企业资质管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseQualificationAdministrationOperationsDubboImpl implements EnterpriseQualificationAdministrationOperations {

    private final EnterpriseQualificationService enterpriseQualificationService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseQualificationResult> pageEnterpriseQualifications(EnterpriseQualificationPageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        EnterpriseQualificationDTO dto = toDto(query);
        Page<EnterpriseQualificationVO> voPage = enterpriseQualificationService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<EnterpriseQualificationResult> records = voPage.getRecords().stream()
                .map(EnterpriseQualificationAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseQualificationResult> listEnterpriseQualifications(EnterpriseQualificationQuery query) {
        EnterpriseQualificationDTO dto = toDto(query);
        List<EnterpriseQualificationVO> vos = enterpriseQualificationService.list(dto);
        return vos.stream().map(EnterpriseQualificationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationResult getEnterpriseQualificationById(Long id) {
        return toResult(enterpriseQualificationService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationActionResult saveEnterpriseQualification(EnterpriseQualificationSaveCommand command) {
        return EnterpriseQualificationActionResult.of(enterpriseQualificationService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationActionResult updateEnterpriseQualification(EnterpriseQualificationUpdateCommand command) {
        return EnterpriseQualificationActionResult.of(enterpriseQualificationService.updateById(toUpdateDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseQualificationActionResult deleteEnterpriseQualificationById(Long id) {
        return EnterpriseQualificationActionResult.of(enterpriseQualificationService.deleteById(id));
    }

    // --- 转换辅助方法 ---

    private static EnterpriseQualificationDTO toDto(EnterpriseQualificationPageQuery query) {
        EnterpriseQualificationDTO dto = new EnterpriseQualificationDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setSocialCreditCodeList(query.getSocialCreditCodeList());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setQualificationType(query.getQualificationType());
        dto.setQualificationName(query.getQualificationName());
        dto.setQualificationCode(query.getQualificationCode());
        dto.setQualificationEndTime(query.getQualificationEndTime());
        dto.setQualificationImg(query.getQualificationImg());
        dto.setUpdatedAt(query.getUpdatedAt());
        dto.setUpdatedBy(query.getUpdatedBy());
        return dto;
    }

    private static EnterpriseQualificationDTO toDto(EnterpriseQualificationQuery query) {
        if (query == null) {
            return new EnterpriseQualificationDTO();
        }
        EnterpriseQualificationDTO dto = new EnterpriseQualificationDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setSocialCreditCodeList(query.getSocialCreditCodeList());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setQualificationType(query.getQualificationType());
        dto.setQualificationName(query.getQualificationName());
        dto.setQualificationCode(query.getQualificationCode());
        dto.setQualificationEndTime(query.getQualificationEndTime());
        dto.setQualificationImg(query.getQualificationImg());
        dto.setUpdatedAt(query.getUpdatedAt());
        dto.setUpdatedBy(query.getUpdatedBy());
        return dto;
    }

    private static EnterpriseQualificationSaveDTO toSaveDto(EnterpriseQualificationSaveCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseQualificationSaveDTO dto = new EnterpriseQualificationSaveDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setQualificationType(command.getQualificationType());
        dto.setQualificationName(command.getQualificationName());
        dto.setQualificationCode(command.getQualificationCode());
        dto.setQualificationEndTime(command.getQualificationEndTime());
        dto.setQualificationImg(command.getQualificationImg());
        dto.setUpdatedAt(command.getUpdatedAt());
        dto.setUpdatedBy(command.getUpdatedBy());
        return dto;
    }

    private static EnterpriseQualificationUpdateDTO toUpdateDto(EnterpriseQualificationUpdateCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseQualificationUpdateDTO dto = new EnterpriseQualificationUpdateDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setQualificationType(command.getQualificationType());
        dto.setQualificationName(command.getQualificationName());
        dto.setQualificationCode(command.getQualificationCode());
        dto.setQualificationEndTime(command.getQualificationEndTime());
        dto.setQualificationImg(command.getQualificationImg());
        dto.setUpdatedAt(command.getUpdatedAt());
        dto.setUpdatedBy(command.getUpdatedBy());
        return dto;
    }

    private static EnterpriseQualificationResult toResult(EnterpriseQualificationVO vo) {
        if (vo == null) {
            return null;
        }
        return EnterpriseQualificationResult.builder()
                .id(vo.getId())
                .socialCreditCode(vo.getSocialCreditCode())
                .enterpriseName(vo.getEnterpriseName())
                .qualificationType(vo.getQualificationType())
                .qualificationName(vo.getQualificationName())
                .qualificationCode(vo.getQualificationCode())
                .qualificationEndTime(vo.getQualificationEndTime())
                .qualificationImg(vo.getQualificationImg())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .build();
    }
}
