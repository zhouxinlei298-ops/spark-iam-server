package org.apollo.oauth.administration.organization.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.organization.StationAdministrationOperations;
import org.apollo.oauth.administration.api.organization.StationPageQuery;
import org.apollo.oauth.administration.api.organization.StationQuery;
import org.apollo.oauth.administration.api.organization.StationResult;
import org.apollo.oauth.administration.api.organization.StationSaveCommand;
import org.apollo.oauth.administration.api.organization.StationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.organization.application.model.StationDTO;
import org.apollo.oauth.administration.organization.application.model.StationSaveDTO;
import org.apollo.oauth.administration.organization.application.model.StationUpdateDTO;
import org.apollo.oauth.administration.organization.application.model.StationVO;
import org.apollo.oauth.administration.organization.application.service.StationService;
import org.springframework.stereotype.Service;

/**
 * 岗位管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class StationAdministrationOperationsDubboImpl implements StationAdministrationOperations {

    private final StationService stationService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<StationResult> pageStations(StationPageQuery query) {
        if (query == null) {
            return PageResult.of(Collections.emptyList(), 0, 0, 0);
        }
        StationDTO dto = toDto(query);
        Page<StationVO> voPage = stationService.page(new Page<>(query.getCurrent(), query.getSize()), dto);
        List<StationResult> records = voPage.getRecords().stream()
                .map(StationAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, voPage.getTotal(), voPage.getCurrent(), voPage.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<StationResult> listStations(StationQuery query) {
        StationDTO dto = toDto(query);
        List<StationVO> vos = stationService.list(dto);
        return vos.stream().map(StationAdministrationOperationsDubboImpl::toResult).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public StationResult getStationById(Long id) {
        return toResult(stationService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveStation(StationSaveCommand command) {
        return stationService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateStation(StationUpdateCommand command) {
        return stationService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteStationById(Long id) {
        return stationService.deleteById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserResult> stationUserList(StationQuery query) {
        StationDTO dto = toDto(query);
        List<UserVO> userVos = stationService.stationUserList(dto);
        return userVos.stream().map(StationAdministrationOperationsDubboImpl::toUserResult).collect(Collectors.toList());
    }

    // --- 转换辅助方法 ---

    private static StationDTO toDto(StationPageQuery query) {
        StationDTO dto = new StationDTO();
        dto.setIdList(query.getIdList());
        dto.setType(query.getType());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setStatus(query.getStatus());
        dto.setDescribe(query.getDescribe());
        return dto;
    }

    private static StationDTO toDto(StationQuery query) {
        if (query == null) {
            return new StationDTO();
        }
        StationDTO dto = new StationDTO();
        dto.setIdList(query.getIdList());
        dto.setType(query.getType());
        dto.setCode(query.getCode());
        dto.setName(query.getName());
        dto.setStatus(query.getStatus());
        dto.setDescribe(query.getDescribe());
        return dto;
    }

    private static StationSaveDTO toSaveDto(StationSaveCommand command) {
        if (command == null) {
            return null;
        }
        StationSaveDTO dto = new StationSaveDTO();
        dto.setType(command.getType());
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        return dto;
    }

    private static StationUpdateDTO toUpdateDto(StationUpdateCommand command) {
        if (command == null) {
            return null;
        }
        StationUpdateDTO dto = new StationUpdateDTO();
        dto.setId(command.getId());
        dto.setType(command.getType());
        dto.setCode(command.getCode());
        dto.setName(command.getName());
        dto.setStatus(command.getStatus());
        dto.setDescribe(command.getDescribe());
        return dto;
    }

    private static StationResult toResult(StationVO vo) {
        if (vo == null) {
            return null;
        }
        return StationResult.builder()
                .id(vo.getId())
                .type(vo.getType())
                .typeName(vo.getTypeName())
                .code(vo.getCode())
                .name(vo.getName())
                .status(vo.getStatus())
                .statusName(vo.getStatusName())
                .describe(vo.getDescribe())
                .members(vo.getMembers())
                .createdBy(vo.getCreatedBy())
                .createdAt(vo.getCreatedAt())
                .updatedBy(vo.getUpdatedBy())
                .updatedAt(vo.getUpdatedAt())
                .tenantId(vo.getTenantId())
                .build();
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
