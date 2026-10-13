package org.apollo.oauth.administration.access.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.access.application.model.RoleDTO;
import org.apollo.oauth.administration.access.application.model.RoleSaveDTO;
import org.apollo.oauth.administration.access.application.model.RoleUpdateDTO;
import org.apollo.oauth.administration.access.application.model.RoleVO;
import org.apollo.oauth.administration.access.application.service.RoleService;
import org.apollo.oauth.administration.api.access.RoleAdministrationOperations;
import org.apollo.oauth.administration.api.access.RolePageQuery;
import org.apollo.oauth.administration.api.access.RoleQuery;
import org.apollo.oauth.administration.api.access.RoleResult;
import org.apollo.oauth.administration.api.access.RoleSaveCommand;
import org.apollo.oauth.administration.api.access.RoleUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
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

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<RoleResult> pageRoles(RolePageQuery query) {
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
        RoleDTO dto = toDto(query);
        List<RoleVO> vos = roleService.list(dto);
        return vos.stream().map(RoleAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResult getRoleById(Long id) {
        return toResult(roleService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveRole(RoleSaveCommand command) {
        return roleService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateRole(RoleUpdateCommand command) {
        return roleService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteRoleById(Long id) {
        return roleService.deleteById(id);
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
