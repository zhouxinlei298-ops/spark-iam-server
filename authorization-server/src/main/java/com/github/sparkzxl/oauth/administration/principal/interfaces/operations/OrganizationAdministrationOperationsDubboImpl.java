package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.oauth.administration.shared.interfaces.support.AdministrationAttributeConditionMapper;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationActionResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationCountResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.principal.user.result.UserResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.OrganizationAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationPageQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.query.OrganizationQuery;
import com.github.sparkzxl.integration.admin.api.principal.organization.result.OrganizationResult;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.organization.command.OrganizationUpdateCommand;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.OrganizationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.OrganizationService;
import org.springframework.stereotype.Service;

/**
 * 组织管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class OrganizationAdministrationOperationsDubboImpl implements OrganizationAdministrationOperations {

    private final OrganizationService organizationService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationResult> pageOrganizations(OrganizationPageQuery query) {
        consumerGuard.assertAllowed();
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        OrganizationDTO dto = toDto(query);
        Page<OrganizationVO> voPage = organizationService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<OrganizationResult> records = voPage.getRecords().stream()
                .map(OrganizationAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> listOrganizations(OrganizationQuery query) {
        consumerGuard.assertAllowed();
        OrganizationDTO dto = toDto(query);
        List<OrganizationVO> vos = organizationService.list(dto);
        return vos.stream().map(OrganizationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> recursiveListOrganizations(OrganizationQuery query) {
        consumerGuard.assertAllowed();
        OrganizationDTO dto = toDto(query);
        List<OrganizationVO> vos = organizationService.organizationRecursiveList(dto);
        return vos.stream().map(OrganizationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationCountResult countOrganizations(OrganizationQuery query) {
        consumerGuard.assertAllowed();
        return OrganizationCountResult.of(organizationService.count(toDto(query)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationById(Long id) {
        consumerGuard.assertAllowed();
        return toResult(organizationService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationByParam(OrganizationQuery query) {
        consumerGuard.assertAllowed();
        return toResult(organizationService.getByParam(toDto(query)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllParentIds(Long id) {
        consumerGuard.assertAllowed();
        return organizationService.findAllParentIdListWithZero(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult saveOrganization(OrganizationSaveCommand command) {
        consumerGuard.assertAllowed();
        return OrganizationWriteResult.of(organizationService.save(toSaveDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationWriteResult updateOrganization(OrganizationUpdateCommand command) {
        consumerGuard.assertAllowed();
        return OrganizationWriteResult.of(organizationService.updateById(toUpdateDto(command)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationActionResult deleteOrganizationById(Long id) {
        consumerGuard.assertAllowed();
        return OrganizationActionResult.of(organizationService.deleteById(id));
    }

    // --- 转换辅助方法 ---

    private static OrganizationDTO toDto(OrganizationPageQuery query) {
        OrganizationDTO dto = new OrganizationDTO();
        dto.setIdList(query.getIdList());
        dto.setOrganizationType(query.getOrganizationType());
        dto.setOrganizationTypeList(query.getOrganizationTypeList());
        dto.setLabel(query.getLabel());
        dto.setParentId(query.getParentId());
        dto.setParentIdList(query.getParentIdList());
        dto.setParentName(query.getParentName());
        dto.setStatus(query.getStatus());
        dto.setDeepPath(query.getDeepPath());
        dto.setQueryDate(query.getQueryDate());
        dto.setRbacEnabled(query.getRbacEnabled());
        dto.setConditionList(AdministrationAttributeConditionMapper.toDomain(query.getConditionList()));
        return dto;
    }

    private static OrganizationDTO toDto(OrganizationQuery query) {
        if (query == null) {
            return new OrganizationDTO();
        }
        OrganizationDTO dto = new OrganizationDTO();
        dto.setIdList(query.getIdList());
        dto.setOrganizationType(query.getOrganizationType());
        dto.setOrganizationTypeList(query.getOrganizationTypeList());
        dto.setLabel(query.getLabel());
        dto.setParentId(query.getParentId());
        dto.setParentIdList(query.getParentIdList());
        dto.setParentName(query.getParentName());
        dto.setStatus(query.getStatus());
        dto.setDeepPath(query.getDeepPath());
        dto.setQueryDate(query.getQueryDate());
        dto.setRbacEnabled(query.getRbacEnabled());
        dto.setConditionList(AdministrationAttributeConditionMapper.toDomain(query.getConditionList()));
        return dto;
    }

    private static OrganizationSaveDTO toSaveDto(OrganizationSaveCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationSaveDTO dto = new OrganizationSaveDTO();
        dto.setLabel(command.getLabel());
        dto.setAbbreviation(command.getAbbreviation());
        dto.setOrganizationType(command.getOrganizationType());
        dto.setOrganizationTypeName(command.getOrganizationTypeName());
        dto.setParentId(command.getParentId());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        dto.setCheckLabel(command.getCheckLabel());
        dto.setCustomData(toJsonObject(command.getCustomData()));
        return dto;
    }

    private static OrganizationUpdateDTO toUpdateDto(OrganizationUpdateCommand command) {
        if (command == null) {
            return null;
        }
        OrganizationUpdateDTO dto = new OrganizationUpdateDTO();
        dto.setId(command.getId());
        dto.setLabel(command.getLabel());
        dto.setAbbreviation(command.getAbbreviation());
        dto.setOrganizationType(command.getOrganizationType());
        dto.setOrganizationTypeName(command.getOrganizationTypeName());
        dto.setParentId(command.getParentId());
        dto.setSort(command.getSort());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        dto.setCheckLabel(command.getCheckLabel());
        dto.setCustomData(toJsonObject(command.getCustomData()));
        return dto;
    }

    private static OrganizationResult toResult(OrganizationVO vo) {
        if (vo == null) {
            return null;
        }
        return OrganizationResult.builder()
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
                .customData(vo.getCustomData())
                .build();
    }

    /**
     * 转换为JsonObject。
     *
     * @param customData custom数据参数
     * @return 处理结果
     */
    private static com.alibaba.fastjson.JSONObject toJsonObject(Map<String, Object> customData) {
        if (customData == null) {
            return null;
        }
        if (customData instanceof com.alibaba.fastjson.JSONObject) {
            return (com.alibaba.fastjson.JSONObject) customData;
        }
        return new com.alibaba.fastjson.JSONObject(customData);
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
                .emailVerified(vo.getEmailVerified())
                .birthdate(vo.getBirthdate())
                .gender(vo.getGender())
                .phoneNumber(vo.getPhoneNumber())
                .phoneNumberVerified(vo.getPhoneNumberVerified())
                .address(vo.getAddress())
                .avatar(com.github.sparkzxl.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(vo.getAvatar()))
                .positionStatus(vo.getPositionStatus())
                .positionStatusName(vo.getPositionStatusName())
                .status(vo.getStatus())
                .build();
    }
}
