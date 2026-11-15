package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oidc.spi;

import com.github.sparkzxl.iam.core.extension.PrincipalMappingException;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.oidc.client.flow.OidcPrincipalMapper;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * ApolloOIDC主体Mapper 接口。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloOidcPrincipalMapper implements OidcPrincipalMapper {

    private final ApolloUserDetailsService userDetailsService;

    /**
     * ApolloOidcPrincipalMapper构造器。
     *
     * @param userDetailsService 用户详情服务参数
     */
    public ApolloOidcPrincipalMapper(ApolloUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    /**
     * 判断外部主体是否可映射。
     *
     * @param registrationId  注册标识
     * @param externalSubject 外部主体
     * @param verifiedClaims  已验证 claims
     * @return 可映射时返回 true
     */
    @Override
    public boolean supports(String registrationId, String externalSubject, Map<String, Object> verifiedClaims) {
        return StringUtils.isNotBlank(externalSubject);
    }

    /**
     * 映射已验证 OIDC 主体。
     *
     * @param registrationId  注册标识
     * @param externalSubject 外部主体
     * @param verifiedClaims  已验证 claims
     * @return 本地主体
     */
    @Override
    public IdentityPrincipal map(String registrationId, String externalSubject,
                                 Map<String, Object> verifiedClaims) {
        try {
            return userDetailsService.loadBySubject(externalSubject).principal();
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
