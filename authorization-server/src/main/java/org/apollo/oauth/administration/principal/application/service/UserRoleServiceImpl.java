package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apollo.oauth.administration.principal.domain.repository.RoleRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.Role;
import org.apollo.oauth.administration.principal.application.model.UserRoleSaveDTO;
import org.apollo.oauth.administration.principal.application.service.UserRoleService;
import org.apollo.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 用户角色信息 服务实现类
 * </p>
 *
 * @author lxy
 * @since 2024-09-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleServiceImpl implements UserRoleService {

    private final RoleRepository roleRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public Boolean cleanEnterpriseRoleAndReSave(UserRoleSaveDTO userRoleSaveDto) {
        // 查询该企业下所有的用户关系
        List<UserRoleRelation> userRoleRelations = userRoleRelationRepository.list(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ENTERPRISE.getCode())
                .eq(UserRoleRelation::getRelationId, userRoleSaveDto.getSocialCreditCode()));

        // 如果不存在，则不需要绑定角色
        if (CollectionUtils.isEmpty(userRoleRelations)) {
            return Boolean.TRUE;
        }

        Set<Long> userIdList = userRoleRelations.stream().map(UserRoleRelation::getUserId).collect(Collectors.toSet());
        List<String> roleCodes = userRoleSaveDto.getRoleCodes();
        ArgumentAssert.notEmpty(roleCodes, "角色ID列表不能为空");
        // 移除现有用户的角色绑定关系
        userRoleRelationRepository.remove(new LambdaQueryWrapper<UserRoleRelation>()
                .eq(UserRoleRelation::getRelationType, RelationTypeEnum.ROLE.getCode())
                .eq(UserRoleRelation::getOrganizationId, 0)
                .in(UserRoleRelation::getUserId, userIdList));
        List<Role> roles = roleRepository.listByRoleCodeList(roleCodes);
        if (CollectionUtils.isEmpty(roles)) {
            return Boolean.TRUE;
        }

        // 构造新的用户角色关系（优化嵌套循环）
        List<UserRoleRelation> userRoleList = roles.stream()
                .flatMap(role -> userIdList.stream().map(userId -> {
                    UserRoleRelation userRoleRelation = new UserRoleRelation();
                    userRoleRelation.setUserId(userId);
                    userRoleRelation.setOrganizationId(0L);
                    userRoleRelation.setRelationType(RelationTypeEnum.ROLE.getCode());
                    userRoleRelation.setRelationId(String.valueOf(role.getId()));
                    return userRoleRelation;
                }))
                .collect(Collectors.toList());
        return userRoleRelationRepository.saveBatch(userRoleList);
    }

}
