package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oauth2.spi;

import com.github.sparkzxl.iam.core.extension.PrincipalMappingException;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oauth2.client.flow.principal.OAuth2PrincipalMapper;
import com.github.sparkzxl.iam.oauth2.client.userinfo.OAuth2UserProfile;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloO认证2主体Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOAuth2PrincipalMapper implements OAuth2PrincipalMapper {

    private final ApolloUserDetailsService userDetailsService;

    /**
     * ApolloOAuth2PrincipalMapper构造器。
     *
     * @param userDetailsService 用户详情服务参数
     */
    public ApolloOAuth2PrincipalMapper(ApolloUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    /**
     * 判断外部资料是否可映射。
     *
     * @param registrationId 注册标识
     * @param profile        外部资料
     * @return 可映射时返回 true
     */
    @Override
    public boolean supports(String registrationId, OAuth2UserProfile profile) {
        return profile != null && StringUtils.isNotBlank(profile.subject());
    }

    /**
     * 映射外部 OAuth2 主体。
     *
     * @param registrationId 注册标识
     * @param profile        外部资料
     * @return 本地主体
     */
    @Override
    public IdentityPrincipal map(String registrationId, OAuth2UserProfile profile) {
        try {
            return userDetailsService.loadBySubject(profile.subject()).principal();
        } catch (UserIdentityNotFoundException exception) {
            throw principalMappingException(exception);
        }
    }

    private PrincipalMappingException principalMappingException(UserIdentityNotFoundException exception) {
        if (exception.reason() == UserIdentityNotFoundException.Reason.INVALID_SUBJECT) {
            return new PrincipalMappingException(PrincipalMappingException.Reason.INVALID_EXTERNAL_IDENTITY);
        }
        if (exception.reason() == UserIdentityNotFoundException.Reason.TENANT_MISMATCH) {
            return new PrincipalMappingException(PrincipalMappingException.Reason.TENANT_MISMATCH);
        }
        return new PrincipalMappingException(PrincipalMappingException.Reason.LOCAL_PRINCIPAL_NOT_FOUND);
    }
}
