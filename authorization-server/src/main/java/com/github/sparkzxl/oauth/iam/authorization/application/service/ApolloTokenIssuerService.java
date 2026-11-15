package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.token.TokenIssuer;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.authentication.AuthenticationEvidence;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientNotFoundException;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.oidc.idtoken.IdTokenClaimsBuilder;
import com.github.sparkzxl.iam.server.oidc.idtoken.IdTokenSigner;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointResponse;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceService;
import com.github.sparkzxl.iam.server.token.issuance.TokenIssuanceSupport;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import java.util.Collections;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Apollo令牌Issuer服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloTokenIssuerService {

    private final RegisteredClientRepository registeredClientRepository;
    private final TokenIssuer tokenIssuer;
    private final IdTokenClaimsBuilder idTokenClaimsBuilder;
    private final IdTokenSigner idTokenSigner;
    private final ApolloUserDetailsService userDetailsService;
    private final AuthorizationService authorizationService;

    /**
     * ApolloTokenIssuerService构造器。
     *
     * @param registeredClientRepository registered客户端Repository参数
     * @param tokenIssuer                令牌Issuer参数
     * @param idTokenClaimsBuilder       ID令牌声明构建器参数
     * @param idTokenSigner              ID令牌Signer参数
     * @param userDetailsService         用户详情服务参数
     * @param authorizationService       授权服务参数
     */
    public ApolloTokenIssuerService(RegisteredClientRepository registeredClientRepository,
                                    TokenIssuer tokenIssuer,
                                    IdTokenClaimsBuilder idTokenClaimsBuilder,
                                    IdTokenSigner idTokenSigner,
                                    ApolloUserDetailsService userDetailsService,
                                    AuthorizationService authorizationService) {
        this.registeredClientRepository = registeredClientRepository;
        this.tokenIssuer = tokenIssuer;
        this.idTokenClaimsBuilder = idTokenClaimsBuilder;
        this.idTokenSigner = idTokenSigner;
        this.userDetailsService = userDetailsService;
        this.authorizationService = authorizationService;
    }

    /**
     * 判断sue令牌。
     *
     * @param appId                应用ID
     * @param subject              主体参数
     * @param grant                授权许可参数
     * @param missingClientMessage missing客户端消息参数
     * @return 处理结果
     */
    public TokenEndpointResponse issueToken(String appId, String subject, OAuth2Grant grant, String missingClientMessage) {
        RegisteredClient registeredClient;
        try {
            registeredClient = registeredClientRepository.findByClientId(appId);
        } catch (RegisteredClientNotFoundException exception) {
            throw new IamException(OAuth2ErrorCodes.INVALID_GRANT, missingClientMessage, exception);
        }
        if (!registeredClient.grantTypes().contains(grant)) {
            throw new IamException(OAuth2ErrorCodes.UNAUTHORIZED_CLIENT, "应用未授权当前登录方式");
        }
        AuthenticatedIdentity identity;
        try {
            identity = userDetailsService.loadBySubject(subject);
        } catch (UserIdentityNotFoundException exception) {
            throw new IamException(OAuth2ErrorCodes.INVALID_GRANT, "用户不存在或已禁用", exception);
        }
        TokenIssuanceSupport issuanceSupport = TokenIssuanceSupport.builder(tokenIssuer)
                .idTokenClaimsBuilder(idTokenClaimsBuilder)
                .idTokenSigner(idTokenSigner)
                .authorizationService(authorizationService)
                .build();
        TokenIssuanceService issuanceService = new TokenIssuanceService(issuanceSupport);
        Set<String> scopes = issuanceService.resolveRegisteredScopes(Collections.emptySet(),
                registeredClient.scopes());
        return issuanceService.issueTokenPair(registeredClient, identity, grant, scopes, true,
                AuthenticationEvidence.from(identity, Collections.emptyMap()));
    }
}
