package org.apollo.oauth.administration.organization.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.organization.OrganizationScopeAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationScopePageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeQuery;
import org.apollo.oauth.administration.api.organization.OrganizationScopeResult;
import org.apollo.oauth.administration.api.organization.OrganizationScopeSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeVO;
import org.apollo.oauth.administration.organization.application.service.OrganizationScopeService;
import org.springframework.stereotype.Service;

/**
 * 组织作用域管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class OrganizationScopeAdministrationOperationsDubboImpl implements OrganizationScopeAdministrationOperations {

    private final OrganizationScopeService organizationScopeService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationScopeResult> pageOrganizationScopes(OrganizationScopePageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        OrganizationScopeDTO dto = toDto(query);
        Page<OrganizationScopeVO> voPage = organizationScopeService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<OrganizationScopeResult> records = voPage.getRecords().stream()
                .map(OrganizationScopeAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationScopeResult> listOrganizationScopes(OrganizationScopeQuery query) {
        OrganizationScopeDTO dto = toDto(query);
        List<OrganizationScopeVO> vos = organizationScopeService.list(dto);
        return vos.stream().map(OrganizationScopeAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveOrganizationScope(OrganizationScopeSaveCommand command) {
        return organizationScopeService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationScopeById(Long id) {
        return organizationScopeService.deleteById(id);
    }

    // --- 转换辅助方法 ---

    private static OrganizationScopeDTO toDto(OrganizationScopePageQuery query) {
        OrganizationScopeDTO dto = new OrganizationScopeDTO();
        dto.setId(query.getId());
        dto.setOrganizationId(query.getOrganizationId());
        dto.setOrganizationIdList(query.getOrganizationIdList());
        dto.setScopeType(query.getScopeType());
        dto.setScopeId(query.getScopeId());
        dto.setAssociatedData(query.getAssociatedData());
        return dto;
    }

    private static OrganizationScopeDTO toDto(OrganizationScopeQuery query) {
        if (query == null) {
            return new OrganizationScopeDTO();
        }
        OrganizationScopeDTO dto = new OrganizationScopeDTO();
        dto.setId(query.getId());
        dto.setOrganizationId(query.getOrganizationId());
        dto.setOrganizationIdList(query.getOrganizationIdList());
        dto.setScopeType(query.getScopeType());
        dto.setScopeId(query.getScopeId());
        dto.setAssociatedData(query.getAssociatedData());
        return dto;
    }

    private static OrganizationScopeSaveDTO toSaveDto(OrganizationScopeSaveCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationScopeSaveDTO dto = new OrganizationScopeSaveDTO();
        dto.setOrganizationId(command.getOrganizationId());
        dto.setScopeType(command.getScopeType());
        dto.setScopeIds(command.getScopeIds());
        return dto;
    }

    private static OrganizationScopeResult toResult(OrganizationScopeVO vo) {
        if (vo == null) {
            return null;
        }
        return OrganizationScopeResult.builder()
                .id(vo.getId())
                .organizationId(vo.getOrganizationId())
                .scopeType(vo.getScopeType())
                .scopeId(vo.getScopeId())
                .organization(toOrgResult(vo.getOrganization()))
                .build();
    }

    private static org.apollo.oauth.administration.api.organization.OrganizationResult toOrgResult(
            org.apollo.oauth.administration.organization.application.model.OrganizationVO vo) {
        if (vo == null) {
            return null;
        }
        return org.apollo.oauth.administration.api.organization.OrganizationResult.builder()
                .id(vo.getId())
                .label(vo.getLabel())
                .abbreviation(vo.getAbbreviation())
                .organizationType(vo.getOrganizationType())
                .organizationTypeName(vo.getOrganizationTypeName())
                .parentId(vo.getParentId())
                .parentName(vo.getParentName())
                .sort(vo.getSort())
                .status(vo.getStatus())
                .describe(vo.getDescribe())
                .createdBy(vo.getCreatedBy())
                .createdAt(vo.getCreatedAt())
                .updatedBy(vo.getUpdatedBy())
                .updatedAt(vo.getUpdatedAt())
                .tenantId(vo.getTenantId())
                .build();
    }
}
