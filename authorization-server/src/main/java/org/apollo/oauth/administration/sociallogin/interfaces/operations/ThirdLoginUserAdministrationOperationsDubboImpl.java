package org.apollo.oauth.administration.sociallogin.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAdministrationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserSaveCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserUpdateCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserValidQuery;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserBindingDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserUpdateDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserVO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserValidDTO;
import org.apollo.oauth.administration.sociallogin.application.service.ThirdLoginUserService;
import org.springframework.stereotype.Service;

/**
 * 第三方登录用户管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@DubboService
@RequiredArgsConstructor
public class ThirdLoginUserAdministrationOperationsDubboImpl implements ThirdLoginUserAdministrationOperations {

    private final ThirdLoginUserService thirdLoginUserService;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ThirdLoginUserResult> listThirdLoginUsers(ThirdLoginUserQuery query) {
        return thirdLoginUserService.list(toDto(query)).stream()
                .map(ThirdLoginUserAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserByParam(ThirdLoginUserQuery query) {
        return toResult(thirdLoginUserService.getByParam(toDto(query)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserResult> pageThirdLoginUsers(ThirdLoginUserPageQuery query) {
        ThirdLoginUserDTO dto = toDto(query);
        long current = query == null || query.getCurrent() <= 0 ? 1 : query.getCurrent();
        long size = query == null || query.getSize() <= 0 ? 10 : query.getSize();
        Page<ThirdLoginUserVO> page = thirdLoginUserService.page(new Page<>(current, size), dto);
        return PageResult.of(page.getRecords().stream()
                .map(ThirdLoginUserAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList()), page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ThirdLoginUserAccountResult> pageThirdLoginUserAccounts(
            ThirdLoginUserAccountPageQuery query) {
        long current = query == null || query.getCurrent() <= 0 ? 1 : query.getCurrent();
        long size = query == null || query.getSize() <= 0 ? 10 : query.getSize();
        Page<ThirdLoginUserAccountVO> page = thirdLoginUserService.pageAccounts(
                new Page<>(current, size), toDto(query));
        return PageResult.of(page.getRecords().stream()
                .map(ThirdLoginUserAdministrationOperationsDubboImpl::toAccountResult)
                .collect(Collectors.toList()), page.getTotal(), page.getCurrent(), page.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult getThirdLoginUserById(Long id) {
        return toResult(thirdLoginUserService.getById(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginUserResult validAppByUser(ThirdLoginUserValidQuery query) {
        ThirdLoginUserValidDTO dto = new ThirdLoginUserValidDTO();
        if (query != null) {
            dto.setPlatUserId(query.getPlatUserId());
            dto.setAccountId(query.getAccountId());
            dto.setUserPhone(query.getUserPhone());
            dto.setPlatform(query.getPlatform());
        }
        return toResult(thirdLoginUserService.validAppByUser(dto));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long saveThirdLoginUser(ThirdLoginUserSaveCommand command) {
        return thirdLoginUserService.save(toSaveDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long updateThirdLoginUser(ThirdLoginUserUpdateCommand command) {
        return thirdLoginUserService.updateById(toUpdateDto(command));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean deleteThirdLoginUserById(Long id) {
        return thirdLoginUserService.deleteById(id);
    }

    private static ThirdLoginUserDTO toDto(ThirdLoginUserQuery query) {
        ThirdLoginUserDTO dto = new ThirdLoginUserDTO();
        if (query != null) {
            dto.setPlatform(query.getPlatform());
            dto.setUuid(query.getUuid());
            dto.setMobile(query.getMobile());
            dto.setUserName(query.getUserName());
            dto.setNickName(query.getNickName());
            dto.setActiveStatus(query.getActiveStatus());
            dto.setUserIdList(query.getUserIdList());
        }
        return dto;
    }

    private static ThirdLoginUserDTO toDto(ThirdLoginUserPageQuery query) {
        ThirdLoginUserDTO dto = new ThirdLoginUserDTO();
        if (query != null) {
            dto.setPlatform(query.getPlatform());
            dto.setUuid(query.getUuid());
            dto.setMobile(query.getMobile());
            dto.setUserName(query.getUserName());
            dto.setNickName(query.getNickName());
            dto.setActiveStatus(query.getActiveStatus());
            dto.setUserIdList(query.getUserIdList());
        }
        return dto;
    }

    private static ThirdLoginUserSaveDTO toSaveDto(ThirdLoginUserSaveCommand command) {
        if (command == null) {
            return null;
        }
        ThirdLoginUserSaveDTO dto = new ThirdLoginUserSaveDTO();
        dto.setId(command.getId());
        dto.setBindings(toBindingModels(command.getBindings()));
        dto.setUserData(command.getUserData());
        dto.setUserIds(command.getUserIds());
        dto.setPlatform(command.getPlatform());
        dto.setUuid(command.getUuid());
        dto.setUserName(command.getUserName());
        dto.setNickName(command.getNickName());
        dto.setMobile(command.getMobile());
        dto.setGender(command.getGender());
        dto.setAvatar(command.getAvatar());
        dto.setLocation(command.getLocation());
        dto.setEmail(command.getEmail());
        dto.setAdditional(command.getAdditional());
        dto.setActiveStatus(command.getActiveStatus());
        dto.setStatus(command.getStatus());
        dto.setAccount(command.getAccount());
        dto.setUserType(command.getUserType());
        dto.setEmployeeCode(command.getEmployeeCode());
        dto.setIdType(command.getIdType());
        dto.setIdNum(command.getIdNum());
        dto.setCompanyName(command.getCompanyName());
        dto.setCreditCode(command.getCreditCode());
        dto.setAttnName(command.getAttnName());
        dto.setAttnPhone(command.getAttnPhone());
        dto.setLegalPerson(command.getLegalPerson());
        dto.setCompanyType(command.getCompanyType());
        return dto;
    }

    private static ThirdLoginUserUpdateDTO toUpdateDto(ThirdLoginUserUpdateCommand command) {
        if (command == null) {
            return null;
        }
        ThirdLoginUserUpdateDTO dto = new ThirdLoginUserUpdateDTO();
        dto.setId(command.getId());
        dto.setUserData(command.getUserData());
        dto.setUserIds(command.getUserIds());
        dto.setPlatform(command.getPlatform());
        dto.setUuid(command.getUuid());
        dto.setUserName(command.getUserName());
        dto.setNickName(command.getNickName());
        dto.setMobile(command.getMobile());
        dto.setGender(command.getGender());
        dto.setAvatar(command.getAvatar());
        dto.setLocation(command.getLocation());
        dto.setEmail(command.getEmail());
        dto.setAdditional(command.getAdditional());
        dto.setActiveStatus(command.getActiveStatus());
        dto.setStatus(command.getStatus());
        dto.setAccount(command.getAccount());
        dto.setUserType(command.getUserType());
        dto.setEmployeeCode(command.getEmployeeCode());
        dto.setIdType(command.getIdType());
        dto.setIdNum(command.getIdNum());
        dto.setCompanyName(command.getCompanyName());
        dto.setCreditCode(command.getCreditCode());
        dto.setAttnName(command.getAttnName());
        dto.setAttnPhone(command.getAttnPhone());
        dto.setLegalPerson(command.getLegalPerson());
        dto.setCompanyType(command.getCompanyType());
        return dto;
    }

    private static ThirdLoginUserResult toResult(ThirdLoginUserVO vo) {
        if (vo == null) {
            return null;
        }
        return ThirdLoginUserResult.builder()
                .id(vo.getId())
                .tenantId(vo.getTenantId())
                .bindings(toBindingContracts(vo.getBindings()))
                .userData(vo.getUserData())
                .userIds(vo.getUserIds())
                .platform(vo.getPlatform())
                .uuid(vo.getUuid())
                .userName(vo.getUserName())
                .nickName(vo.getNickName())
                .mobile(vo.getMobile())
                .gender(vo.getGender())
                .avatar(vo.getAvatar())
                .location(vo.getLocation())
                .email(vo.getEmail())
                .additional(vo.getAdditional())
                .activeStatus(vo.getActiveStatus())
                .status(vo.getStatus())
                .createdAt(vo.getCreatedAt())
                .createdBy(vo.getCreatedBy())
                .updatedAt(vo.getUpdatedAt())
                .updatedBy(vo.getUpdatedBy())
                .account(vo.getAccount())
                .userType(vo.getUserType())
                .employeeCode(vo.getEmployeeCode())
                .idType(vo.getIdType())
                .idNum(vo.getIdNum())
                .companyName(vo.getCompanyName())
                .creditCode(vo.getCreditCode())
                .attnName(vo.getAttnName())
                .attnPhone(vo.getAttnPhone())
                .legalPerson(vo.getLegalPerson())
                .companyType(vo.getCompanyType())
                .build();
    }

    private static ThirdLoginUserAccountDTO toDto(ThirdLoginUserAccountPageQuery query) {
        ThirdLoginUserAccountDTO dto = new ThirdLoginUserAccountDTO();
        if (query != null) {
            dto.setTenantId(query.getTenantId());
            dto.setUuid(query.getUuid());
            dto.setPlatform(query.getPlatform());
            dto.setMobile(query.getMobile());
            dto.setUserName(query.getUserName());
            dto.setNickName(query.getNickName());
            dto.setActiveStatus(query.getActiveStatus());
            dto.setCallbackId(query.getCallbackId());
            dto.setUserIdList(query.getUserIdList());
        }
        return dto;
    }

    private static ThirdLoginUserAccountResult toAccountResult(ThirdLoginUserAccountVO vo) {
        if (vo == null) {
            return null;
        }
        return ThirdLoginUserAccountResult.builder()
                .id(vo.getId())
                .bindingId(vo.getBindingId())
                .tenantId(vo.getTenantId())
                .callbackId(vo.getCallbackId())
                .userId(vo.getUserId())
                .platform(vo.getPlatform())
                .uuid(vo.getUuid())
                .userName(vo.getUserName())
                .nickName(vo.getNickName())
                .mobile(vo.getMobile())
                .activeStatus(vo.getActiveStatus())
                .status(vo.getStatus())
                .account(vo.getAccount())
                .userType(vo.getUserType())
                .employeeCode(vo.getEmployeeCode())
                .idType(vo.getIdType())
                .idNum(vo.getIdNum())
                .companyName(vo.getCompanyName())
                .creditCode(vo.getCreditCode())
                .attnName(vo.getAttnName())
                .attnPhone(vo.getAttnPhone())
                .legalPerson(vo.getLegalPerson())
                .companyType(vo.getCompanyType())
                .createdAt(vo.getCreatedAt())
                .updatedAt(vo.getUpdatedAt())
                .build();
    }

    private static List<ThirdLoginUserBindingDTO> toBindingModels(
            List<org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserBinding> bindings) {
        if (bindings == null) {
            return null;
        }
        return bindings.stream().map(binding -> new ThirdLoginUserBindingDTO()
                        .setId(binding.getId())
                        .setCallbackId(binding.getCallbackId())
                        .setUserId(binding.getUserId()))
                .collect(Collectors.toList());
    }

    private static List<org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserBinding> toBindingContracts(
            List<ThirdLoginUserBindingDTO> bindings) {
        if (bindings == null) {
            return null;
        }
        return bindings.stream().map(binding -> org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserBinding.builder()
                        .id(binding.getId())
                        .callbackId(binding.getCallbackId())
                        .userId(binding.getUserId())
                        .build())
                .collect(Collectors.toList());
    }
}
