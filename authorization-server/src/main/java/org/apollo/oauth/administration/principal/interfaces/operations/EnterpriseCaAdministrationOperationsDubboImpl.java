package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaActionResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseCaSaveCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.apollo.oauth.administration.principal.application.model.EnterpriseCaDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseCaSaveDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseCaVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseCaService;
import org.springframework.stereotype.Service;

/**
 * 企业CA管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class EnterpriseCaAdministrationOperationsDubboImpl implements EnterpriseCaAdministrationOperations {

    private final EnterpriseCaService enterpriseCaService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<EnterpriseCaResult> pageEnterpriseCas(EnterpriseCaPageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        EnterpriseCaDTO dto = toDto(query);
        Page<EnterpriseCaVO> voPage = enterpriseCaService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<EnterpriseCaResult> records = voPage.getRecords().stream()
                .map(EnterpriseCaAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EnterpriseCaResult> listEnterpriseCasBySocialCode(String socialCode) {
        List<EnterpriseCaVO> vos = enterpriseCaService.getEnterpriseAuthBySocialCode(socialCode);
        return vos.stream().map(EnterpriseCaAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaResult getEnterpriseCaByParam(EnterpriseCaQuery query) {
        return toResult(enterpriseCaService.insideGetOneByParam(toDto(query)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaActionResult saveEnterpriseCa(EnterpriseCaSaveCommand command) {
        return EnterpriseCaActionResult.of(enterpriseCaService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EnterpriseCaActionResult deleteEnterpriseCaById(Long id) {
        return EnterpriseCaActionResult.of(enterpriseCaService.deleteById(id));
    }

    // --- 转换辅助方法 ---

    private static EnterpriseCaDTO toDto(EnterpriseCaPageQuery query) {
        EnterpriseCaDTO dto = new EnterpriseCaDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setCaSupplier(query.getCaSupplier());
        dto.setCaSupplierName(query.getCaSupplierName());
        dto.setCaUkeySn(query.getCaUkeySn());
        dto.setBindTime(query.getBindTime());
        dto.setBindUserId(query.getBindUserId());
        dto.setBindUserAccount(query.getBindUserAccount());
        dto.setBindUserName(query.getBindUserName());
        dto.setChannelId(query.getChannelId());
        dto.setCaIssuer(query.getCaIssuer());
        dto.setEffectiveTime(query.getEffectiveTime());
        dto.setExpirationTime(query.getExpirationTime());
        dto.setCaOriginalData(query.getCaOriginalData());
        dto.setStatus(query.getStatus());
        dto.setUpdatedBy(query.getUpdatedBy());
        return dto;
    }

    private static EnterpriseCaDTO toDto(EnterpriseCaQuery query) {
        if (query == null) {
            return new EnterpriseCaDTO();
        }
        EnterpriseCaDTO dto = new EnterpriseCaDTO();
        dto.setId(query.getId());
        dto.setSocialCreditCode(query.getSocialCreditCode());
        dto.setEnterpriseName(query.getEnterpriseName());
        dto.setCaSupplier(query.getCaSupplier());
        dto.setCaSupplierName(query.getCaSupplierName());
        dto.setCaUkeySn(query.getCaUkeySn());
        dto.setBindTime(query.getBindTime());
        dto.setBindUserId(query.getBindUserId());
        dto.setBindUserAccount(query.getBindUserAccount());
        dto.setBindUserName(query.getBindUserName());
        dto.setChannelId(query.getChannelId());
        dto.setCaIssuer(query.getCaIssuer());
        dto.setEffectiveTime(query.getEffectiveTime());
        dto.setExpirationTime(query.getExpirationTime());
        dto.setCaOriginalData(query.getCaOriginalData());
        dto.setStatus(query.getStatus());
        dto.setUpdatedBy(query.getUpdatedBy());
        return dto;
    }

    private static EnterpriseCaSaveDTO toSaveDto(EnterpriseCaSaveCommand command) {
        if (command == null) {
            return null;
        }
        EnterpriseCaSaveDTO dto = new EnterpriseCaSaveDTO();
        dto.setId(command.getId());
        dto.setSocialCreditCode(command.getSocialCreditCode());
        dto.setEnterpriseName(command.getEnterpriseName());
        dto.setCaSupplier(command.getCaSupplier());
        dto.setCaSupplierName(command.getCaSupplierName());
        dto.setCaUkeySn(command.getCaUkeySn());
        dto.setBindTime(command.getBindTime());
        dto.setBindUserId(command.getBindUserId());
        dto.setBindUserAccount(command.getBindUserAccount());
        dto.setBindUserName(command.getBindUserName());
        dto.setChannelId(command.getChannelId());
        dto.setEffectiveTime(command.getEffectiveTime());
        dto.setExpirationTime(command.getExpirationTime());
        dto.setCaIssuer(command.getCaIssuer());
        dto.setCaOriginalData(command.getCaOriginalData());
        dto.setStatus(command.getStatus());
        dto.setUpdatedBy(command.getUpdatedBy());
        return dto;
    }

    private static EnterpriseCaResult toResult(EnterpriseCaVO vo) {
        if (vo == null) {
            return null;
        }
        return EnterpriseCaResult.builder()
                .id(vo.getId())
                .tenantId(vo.getTenantId())
                .socialCreditCode(vo.getSocialCreditCode())
                .enterpriseName(vo.getEnterpriseName())
                .caSupplier(vo.getCaSupplier())
                .caSupplierName(vo.getCaSupplierName())
                .caUkeySn(vo.getCaUkeySn())
                .bindTime(vo.getBindTime())
                .bindUserId(vo.getBindUserId())
                .bindUserAccount(vo.getBindUserAccount())
                .bindUserName(vo.getBindUserName())
                .channelId(vo.getChannelId())
                .caIssuer(vo.getCaIssuer())
                .effectiveTime(vo.getEffectiveTime())
                .expirationTime(vo.getExpirationTime())
                .caOriginalData(vo.getCaOriginalData())
                .status(vo.getStatus())
                .createdAt(vo.getCreatedAt())
                .createdBy(vo.getCreatedBy())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .build();
    }
}
