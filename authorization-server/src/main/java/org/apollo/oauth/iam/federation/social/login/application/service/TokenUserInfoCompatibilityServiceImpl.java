package org.apollo.oauth.iam.federation.social.login.application.service;

import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.AuthorizationTokenType;
import java.util.LinkedHashMap;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileQuery;
import org.apollo.oauth.administration.shared.contract.identity.UserProfileSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 令牌用户信息Compatibility服务实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class TokenUserInfoCompatibilityServiceImpl implements TokenUserInfoCompatibilityService {

    private final AuthorizationService authorizationService;
    private final UserProfileQuery userProfileQuery;

    /**
     * TokenUserInfoCompatibilityServiceImpl构造器。
     *
     * @param authorizationService 授权服务参数
     * @param userProfileQuery     用户资料查询条件
     */
    public TokenUserInfoCompatibilityServiceImpl(AuthorizationService authorizationService,
                                                 UserProfileQuery userProfileQuery) {
        this.authorizationService = authorizationService;
        this.userProfileQuery = userProfileQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public TokenUserInfoResult userinfo(String accessToken) {
        ArgumentAssert.notEmpty(accessToken, "Token参数不能为空");
        Authorization authorization = authorizationService.findByToken(accessToken,
                        AuthorizationTokenType.ACCESS_TOKEN)
                .orElseThrow(() -> new LoginExpireException("登录已过期"));
        ArgumentAssert.isTrue(authorization.accessToken() != null && authorization.accessToken().isActive(), "登录已过期");
        AuthenticatedIdentity identity = authorization.identity();
        ArgumentAssert.isFalse(identity == null || identity.principal() == null, "登录用户不存在");
        ArgumentAssert.isTrue(StringUtils.isNoneBlank(identity.principal().tenantId(),
                identity.principal().username(),
                identity.principal().subject()), "登录用户不存在");

        UserProfileSnapshot detail = userProfileQuery.findByUsername(identity.principal().tenantId(), identity.principal().username());
        ArgumentAssert.isTrue(identity.principal().subject().equals(detail.getId()), "登录用户不存在");
        return response(detail);
    }

    private TokenUserInfoResult response(UserProfileSnapshot detail) {
        return TokenUserInfoResult.builder()
                .id(detail.getId())
                .userCode(detail.getUserCode())
                .userType(detail.getUserType())
                .userTypeName(detail.getUserTypeName())
                .rbacModel(detail.getRbacModel())
                .rbacModelName(detail.getRbacModelName())
                .username(detail.getUsername())
                .name(detail.getName())
                .nickname(detail.getNickname())
                .email(detail.getEmail())
                .emailVerified(detail.getEmailVerified())
                .birthdate(detail.getBirthdate())
                .gender(detail.getGender())
                .phoneNumber(detail.getPhoneNumber())
                .phoneNumberVerified(detail.getPhoneNumberVerified())
                .address(detail.getAddress())
                .avatar(detail.getAvatar())
                .status(detail.getEnabled())
                .createdBy(detail.getCreatedBy())
                .createdAt(detail.getCreatedAt())
                .updatedBy(detail.getUpdatedBy())
                .updatedAt(detail.getUpdatedAt())
                .customData(new LinkedHashMap<>(detail.getCustomData()))
                .build();
    }

}
