package org.apollo.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.principal.application.model.UserDetailInfo;
import org.apollo.oauth.administration.principal.application.service.UserService;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileNotFoundException;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileQuery;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileSnapshot;
import org.springframework.stereotype.Component;

/**
 * 管理用户资料查询对象。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Component
public class AdministrationUserProfileQuery implements UserProfileQuery {

    private final UserService userService;

    /**
     * AdministrationUserProfileQuery构造器。
     *
     * @param userService 用户服务参数
     */
    public AdministrationUserProfileQuery(UserService userService) {
        this.userService = userService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserProfileSnapshot findByUsername(String tenantId, String username) {
        if (StringUtils.isAnyBlank(tenantId, username)) {
            throw new UserProfileNotFoundException();
        }
        UserDetailInfo detail = userService.getDetailByTenantIdAndUsername(tenantId, username);
        if (detail == null || !Boolean.TRUE.equals(detail.getStatus())) {
            throw new UserProfileNotFoundException();
        }
        Map<String, Object> customData = detail.getCustomData() == null
                ? Collections.emptyMap() : new LinkedHashMap<>(detail.getCustomData());
        return new UserProfileSnapshot(detail.getId(), detail.getUserCode(), detail.getUserType(),
                detail.getUserTypeName(), detail.getRbacModel(), detail.getRbacModelName(), detail.getUsername(),
                detail.getName(), detail.getNickname(), detail.getEmail(), detail.getEmailVerified(),
                detail.getBirthdate(), detail.getGender(), detail.getPhoneNumber(), detail.getPhoneNumberVerified(),
                detail.getAddress(), org.apollo.oauth.administration.principal.application.convert.UserConvert.INSTANCE.mapAvatar(detail.getAvatar()), detail.getStatus(), detail.getCreatedBy(),
                detail.getCreatedAt(), detail.getUpdatedBy(), detail.getUpdatedAt(), customData);
    }
}
