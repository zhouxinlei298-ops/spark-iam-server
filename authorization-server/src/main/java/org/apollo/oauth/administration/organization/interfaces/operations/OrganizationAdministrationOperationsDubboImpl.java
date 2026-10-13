package org.apollo.oauth.administration.organization.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.organization.OrganizationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.OrganizationPageQuery;
import org.apollo.oauth.administration.api.organization.OrganizationQuery;
import org.apollo.oauth.administration.api.organization.OrganizationResult;
import org.apollo.oauth.administration.api.organization.OrganizationSaveCommand;
import org.apollo.oauth.administration.api.organization.OrganizationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.organization.application.model.OrganizationDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationScopeDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.OrganizationVO;
import org.apollo.oauth.administration.organization.application.service.OrganizationService;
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

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<OrganizationResult> pageOrganizations(OrganizationPageQuery query) {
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
        OrganizationDTO dto = toDto(query);
        List<OrganizationVO> vos = organizationService.list(dto);
        return vos.stream().map(OrganizationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<OrganizationResult> recursiveListOrganizations(OrganizationQuery query) {
        OrganizationDTO dto = toDto(query);
        List<OrganizationVO> vos = organizationService.organizationRecursiveList(dto);
        return vos.stream().map(OrganizationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long countOrganizations(OrganizationQuery query) {
        return organizationService.count(toDto(query));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationById(Long id) {
        return toResult(organizationService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OrganizationResult getOrganizationByParam(OrganizationQuery query) {
        return toResult(organizationService.getByParam(toDto(query)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> findAllParentIds(Long id) {
        return organizationService.findAllParentIdListWithZero(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveOrganization(OrganizationSaveCommand command) {
        return organizationService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateOrganization(OrganizationUpdateCommand command) {
        return organizationService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteOrganizationById(Long id) {
        return organizationService.deleteById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> organizationUserList(OrganizationQuery query) {
        List<UserVO> userVos = organizationService.organizationUserList(toDto(query));
        return userVos.stream().map(OrganizationAdministrationOperationsDubboImpl::toUserResult).collect(Collectors.toList());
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
        dto.setNotContainScope(toScopeDto(query.getNotContainScope()));
        dto.setConditionList(toDomainConditions(query.getConditionList()));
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
        dto.setNotContainScope(toScopeDto(query.getNotContainScope()));
        dto.setConditionList(toDomainConditions(query.getConditionList()));
        return dto;
    }

    private static OrganizationScopeDTO toScopeDto(
            org.apollo.oauth.administration.api.organization.OrganizationScopeQuery scope) {
        if (scope == null) {
            return null;
        }
        OrganizationScopeDTO dto = new OrganizationScopeDTO();
        dto.setId(scope.getId());
        dto.setOrganizationId(scope.getOrganizationId());
        dto.setOrganizationIdList(scope.getOrganizationIdList());
        dto.setScopeType(scope.getScopeType());
        dto.setScopeId(scope.getScopeId());
        dto.setAssociatedData(scope.getAssociatedData());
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

    private static List<org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition> toDomainConditions(
            List<org.apollo.oauth.administration.api.organization.AttributeCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return Collections.emptyList();
        }
        List<org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition> result = new ArrayList<>(conditions.size());
        for (org.apollo.oauth.administration.api.organization.AttributeCondition c : conditions) {
            org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition dc =
                    new org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition();
            dc.setFieldCode(c.getFieldCode());
            dc.setDataType(c.getDataType());
            dc.setCondition(c.getCondition());
            dc.setActualValue(c.getActualValue());
            dc.setDataKey(c.getDataKey());
            result.add(dc);
        }
        return result;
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
                .avatar(vo.getAvatar())
                .positionStatus(vo.getPositionStatus())
                .positionStatusName(vo.getPositionStatusName())
                .status(vo.getStatus())
                .build();
    }
}
