package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupActionResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationGroupAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationGroupQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationGroupResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationGroupUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationGroupVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationGroupService;
import org.springframework.stereotype.Service;

/**
 * 组织组管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class OrganizationGroupAdministrationOperationsDubboImpl implements OrganizationGroupAdministrationOperations {

    private final OrganizationGroupService organizationGroupService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationGroupResult> pageOrganizationGroups(OrganizationGroupPageQuery query) {
        consumerGuard.assertAllowed();
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        OrganizationGroupDTO dto = toDto(query);
        Page<OrganizationGroupVO> voPage = organizationGroupService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<OrganizationGroupResult> records = voPage.getRecords().stream()
                .map(OrganizationGroupAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationGroupResult> listOrganizationGroups(OrganizationGroupQuery query) {
        consumerGuard.assertAllowed();
        OrganizationGroupDTO dto = toDto(query);
        List<OrganizationGroupVO> vos = organizationGroupService.list(dto);
        return vos.stream().map(OrganizationGroupAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupResult getOrganizationGroupById(Long id) {
        consumerGuard.assertAllowed();
        return toResult(organizationGroupService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupActionResult saveOrganizationGroup(OrganizationGroupSaveCommand command) {
        consumerGuard.assertAllowed();
        return OrganizationGroupActionResult.of(organizationGroupService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupActionResult updateOrganizationGroup(OrganizationGroupUpdateCommand command) {
        consumerGuard.assertAllowed();
        return OrganizationGroupActionResult.of(organizationGroupService.updateById(toUpdateDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationGroupActionResult deleteOrganizationGroupById(Long id) {
        consumerGuard.assertAllowed();
        return OrganizationGroupActionResult.of(organizationGroupService.deleteById(id));
    }

    // --- 转换辅助方法 ---

    private static OrganizationGroupDTO toDto(OrganizationGroupPageQuery query) {
        OrganizationGroupDTO dto = new OrganizationGroupDTO();
        dto.setId(query.getId());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setType(query.getType());
        dto.setSort(query.getSort());
        dto.setStatus(query.getStatus());
        dto.setDescribe(query.getDescribe());
        dto.setExcludeCodeList(query.getExcludeCodeList());
        return dto;
    }

    private static OrganizationGroupDTO toDto(OrganizationGroupQuery query) {
        if (query == null) {
            return new OrganizationGroupDTO();
        }
        OrganizationGroupDTO dto = new OrganizationGroupDTO();
        dto.setId(query.getId());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setType(query.getType());
        dto.setSort(query.getSort());
        dto.setStatus(query.getStatus());
        dto.setDescribe(query.getDescribe());
        dto.setExcludeCodeList(query.getExcludeCodeList());
        return dto;
    }

    private static OrganizationGroupSaveDTO toSaveDto(OrganizationGroupSaveCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationGroupSaveDTO dto = new OrganizationGroupSaveDTO();
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setType(command.getType());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        return dto;
    }

    private static OrganizationGroupUpdateDTO toUpdateDto(OrganizationGroupUpdateCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationGroupUpdateDTO dto = new OrganizationGroupUpdateDTO();
        dto.setId(command.getId());
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setType(command.getType());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        return dto;
    }

    private static OrganizationGroupResult toResult(OrganizationGroupVO vo) {
        if (vo == null) {
            return null;
        }
        return OrganizationGroupResult.builder()
                .id(vo.getId())
                .tenantId(vo.getTenantId())
                .code(vo.getCode())
                .name(vo.getName())
                .type(vo.getType())
                .sort(vo.getSort())
                .count(vo.getCount())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .describe(vo.getDescribe())
                .createdAt(vo.getCreatedAt())
                .createdBy(vo.getCreatedBy())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .build();
    }
}
