package org.apollo.oauth.administration.protection.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.protection.sdk.exception.ProtectedWriteException;
import org.apollo.protection.sdk.operation.ProtectionSearchTokenPreparer;
import org.springframework.stereotype.Service;

/**
 * 用户Protection服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
public class UserProtectionService {

    private final ProtectionSearchTokenPreparer searchTokenPreparer;
    private final ProtectedFieldValueRepository protectedFieldValueRepository;
    private final UserRepository userRepository;
    private final UserRoleRelationRepository userRoleRelationRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * UserProtectionService构造器。
     *
     * @param searchTokenPreparer           search令牌Preparer参数
     * @param protectedFieldValueRepository 保护字段值Repository参数
     * @param userRepository                用户Repository参数
     * @param userRoleRelationRepository    用户角色关系Repository参数
     * @param currentTenantProvider         当前租户提供方参数
     */
    public UserProtectionService(ProtectionSearchTokenPreparer searchTokenPreparer,
                                 ProtectedFieldValueRepository protectedFieldValueRepository,
                                 UserRepository userRepository,
                                 UserRoleRelationRepository userRoleRelationRepository,
                                 CurrentTenantProvider currentTenantProvider) {
        this.searchTokenPreparer = searchTokenPreparer;
        this.protectedFieldValueRepository = protectedFieldValueRepository;
        this.userRepository = userRepository;
        this.userRoleRelationRepository = userRoleRelationRepository;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 查询激活用户。
     *
     * @param phoneNumber 手机号编号参数
     * @return 结果列表，无匹配记录时为空
     */
    public List<User> findActiveUsers(String phoneNumber) {
        List<Long> ids = protectedFieldValueRepository.listByEqIdx(tenantId(), ProtectionOwnerType.USER.getCode(),
                        ProtectedFieldCode.USER_PHONE, exactIndex(ProtectedFieldCode.USER_PHONE, phoneNumber)).stream()
                .map(ProtectedFieldValue::getOwnerId).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(ids)) {
            return Collections.emptyList();
        }
        return userRepository.list(new LambdaQueryWrapper<User>().in(User::getId, ids).eq(User::getStatus, Boolean.TRUE));
    }

    /**
     * 查询激活用户组织。
     *
     * @param phoneNumber     手机号编号参数
     * @param organizationIds 组织ID集合
     * @return 处理结果
     */
    public User findActiveUserByOrganization(String phoneNumber, List<Long> organizationIds) {
        if (CollectionUtils.isEmpty(organizationIds)) {
            return null;
        }
        return userRoleRelationRepository.getUserByOrganizationIdAndPhoneIndex(organizationIds, tenantId(),
                exactIndex(ProtectedFieldCode.USER_PHONE, phoneNumber));
    }

    /**
     * masked值。
     *
     * @param userIds   用户ID集合
     * @param fieldCode 字段编码参数
     * @return 键值对结果
     */
    public Map<Long, String> maskedValues(Collection<Long> userIds, String fieldCode) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Collections.emptyMap();
        }
        return protectedFieldValueRepository.list(tenantId(), ProtectionOwnerType.USER.getCode(), userIds, fieldCode).stream()
                .collect(Collectors.toMap(ProtectedFieldValue::getOwnerId, ProtectedFieldValue::getMaskedValue));
    }

    /**
     * masked值。
     *
     * @param tenantId   租户ID
     * @param userId     用户ID
     * @param fieldCodes 字段编码参数
     * @return 键值对结果
     */
    public Map<String, String> maskedValues(String tenantId, Long userId, Collection<String> fieldCodes) {
        if (userId == null || CollectionUtils.isEmpty(fieldCodes)) {
            return Collections.emptyMap();
        }
        return protectedFieldValueRepository.list(tenantId, ProtectionOwnerType.USER.getCode(),
                        Collections.singletonList(userId)).stream()
                .filter(value -> fieldCodes.contains(value.getFieldCode()))
                .collect(Collectors.toMap(ProtectedFieldValue::getFieldCode, ProtectedFieldValue::getMaskedValue));
    }

    /**
     * masked值。
     *
     * @param userId    用户ID
     * @param fieldCode 字段编码参数
     * @return 字符串结果
     */
    public String maskedValue(Long userId, String fieldCode) {
        return maskedValue(tenantId(), userId, fieldCode);
    }

    /**
     * masked值。
     *
     * @param tenantId  租户ID
     * @param userId    用户ID
     * @param fieldCode 字段编码参数
     * @return 字符串结果
     */
    public String maskedValue(String tenantId, Long userId, String fieldCode) {
        ProtectedFieldValue value = protectedFieldValueRepository.get(tenantId, ProtectionOwnerType.USER.getCode(), userId, fieldCode);
        return value == null ? null : value.getMaskedValue();
    }

    /**
     * 当前租户ID。
     *
     * @return 字符串结果
     */
    public String currentTenantId() {
        return tenantId();
    }

    private String exactIndex(String fieldCode, String plaintext) {
        return searchTokenPreparer.prepareExactToken(ProtectionOwnerType.USER.getCode(), fieldCode, plaintext);
    }

    private String tenantId() {
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new ProtectedWriteException("protected user operation requires a tenant context");
        }
        return tenantId;
    }
}
