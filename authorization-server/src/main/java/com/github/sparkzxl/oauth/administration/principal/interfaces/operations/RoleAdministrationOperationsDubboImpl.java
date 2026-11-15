package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleService;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Service;

/**
 * 角色管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class RoleAdministrationOperationsDubboImpl implements RoleAdministrationOperations {

    private final RoleService roleService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<RoleResult> pageRoles(RolePageQuery query) {
        consumerGuard.assertAllowed();
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        RoleDTO dto = toDto(query);
        Page<RoleVO> voPage = roleService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<RoleResult> records = voPage.getRecords().stream()
                .map(RoleAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleResult> listRoles(RoleQuery query) {
        consumerGuard.assertAllowed();
        RoleDTO dto = toDto(query);
        List<RoleVO> vos = roleService.list(dto);
        return vos.stream().map(RoleAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResult getRoleById(Long id) {
        consumerGuard.assertAllowed();
        return toResult(roleService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleWriteResult saveRole(RoleSaveCommand command) {
        consumerGuard.assertAllowed();
        return RoleWriteResult.of(roleService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleWriteResult updateRole(RoleUpdateCommand command) {
        consumerGuard.assertAllowed();
        return RoleWriteResult.of(roleService.updateById(toUpdateDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleActionResult deleteRoleById(Long id) {
        consumerGuard.assertAllowed();
        return RoleActionResult.of(roleService.deleteById(id));
    }

    // --- 转换辅助方法 ---

    private static RoleDTO toDto(RolePageQuery query) {
        RoleDTO dto = new RoleDTO();
        dto.setType(query.getType());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setDescribe(query.getDescribe());
        dto.setStatus(query.getStatus());
        dto.setEditStatus(query.getEditStatus());
        return dto;
    }

    private static RoleDTO toDto(RoleQuery query) {
        if (query == null) {
            return new RoleDTO();
        }
        RoleDTO dto = new RoleDTO();
        dto.setType(query.getType());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setDescribe(query.getDescribe());
        dto.setStatus(query.getStatus());
        dto.setEditStatus(query.getEditStatus());
        return dto;
    }

    private static RoleSaveDTO toSaveDto(RoleSaveCommand command) {
        if (command == null) {
            return null;
        }
        RoleSaveDTO dto = new RoleSaveDTO();
        dto.setType(command.getType());
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setDescribe(command.getDescribe());
        dto.setStatus(command.getStatus());
        dto.setEditStatus(command.getEditStatus());
        return dto;
    }

    private static RoleUpdateDTO toUpdateDto(RoleUpdateCommand command) {
        if (command == null) {
            return null;
        }
        RoleUpdateDTO dto = new RoleUpdateDTO();
        dto.setId(command.getId());
        dto.setType(command.getType());
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setDescribe(command.getDescribe());
        dto.setStatus(command.getStatus());
        dto.setEditStatus(command.getEditStatus());
        return dto;
    }

    private static RoleResult toResult(RoleVO vo) {
        if (vo == null) {
            return null;
        }
        return RoleResult.builder()
                .id(vo.getId())
                .type(vo.getType())
                .typeName(vo.getTypeName())
                .code(vo.getCode())
                .name(vo.getName())
                .describe(vo.getDescribe())
                .members(vo.getMembers())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .editStatus(vo.getEditStatus())
                .editStatusName(vo.getEditStatusName())
                .createdBy(vo.getCreatedBy())
                .createdAt(vo.getCreatedAt())
                .updatedBy(vo.getUpdatedBy())
                .updatedAt(vo.getUpdatedAt())
                .tenantId(vo.getTenantId())
                .build();
    }
}
