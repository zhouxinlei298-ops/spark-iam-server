package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.interaction.AuthorizationInteractionTypeValues;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.flow.FlowResult;
import com.github.sparkzxl.iam.oauth2.client.authorization.OAuth2CallbackRequest;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import com.github.sparkzxl.iam.social.SocialLoginRoute;
import com.github.sparkzxl.iam.social.flow.SocialLoginAuthenticationRequest;
import com.github.sparkzxl.iam.social.flow.SocialLoginFlow;
import com.github.sparkzxl.iam.social.flow.model.SocialLoginRequest;
import com.github.sparkzxl.iam.social.provider.SocialLoginProvider;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStep;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionType;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginPolicyQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationSocialProviderSnapshot;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.SocialInteractionCallbackResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.SocialInteractionState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.AuthorizationSocialProviderFacade;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.SocialInteractionStateIndex;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.TenantInteractionPageUrlResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionSocialAuthorizeDTO;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionServiceImpl.getAuthorizationInteractionContext;

/**
 * Apollo社交交互服务。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-06 16:52:21
 */
@Service
@IamFeatureEnabled("social")
public class ApolloSocialInteractionService {

    private static final String SOCIAL_PROVIDER = "apollo_social_provider";
    /**
     * 社交 state 与交互绑定的存活时间
     */
    private static final Duration SOCIAL_STATE_TTL = Duration.ofMinutes(5);

    private final AuthorizationInteractionStore interactionStore;
    private final TenantLoginPolicyQuery applicationLoginPolicyQuery;
    private final AuthorizationSocialProviderFacade providerQuery;
    private final SocialLoginRoute socialLoginRoute;
    private final SocialInteractionStateIndex stateIndex;
    private final SocialLoginFlow socialLoginFlow;
    private final ApolloUserDetailsService userDetailsService;
    private final SocialCallbackUriFactory socialCallbackUriFactory;
    private final TenantInteractionPageUrlResolver pageUrlResolver;

    /**
     * ApolloSocialInteractionService构造器。
     *
     * @param interactionStore            交互Store参数
     * @param applicationLoginPolicyQuery 应用登录策略查询条件
     * @param providerQuery               提供方查询条件
     * @param socialLoginRoute            社交登录Route参数
     * @param stateIndex                  stateIndex参数
     * @param socialLoginFlow             社交登录流程参数
     * @param userDetailsService          用户详情服务参数
     * @param socialCallbackUriFactory    社交回调URI工厂参数
     * @param pageUrlResolver             分页URL解析器参数
     */
    public ApolloSocialInteractionService(AuthorizationInteractionStore interactionStore,
                                          TenantLoginPolicyQuery applicationLoginPolicyQuery,
                                          AuthorizationSocialProviderFacade providerQuery,
                                          SocialLoginRoute socialLoginRoute,
                                          SocialInteractionStateIndex stateIndex,
                                          SocialLoginFlow socialLoginFlow,
                                          ApolloUserDetailsService userDetailsService,
                                          SocialCallbackUriFactory socialCallbackUriFactory,
                                          TenantInteractionPageUrlResolver pageUrlResolver) {

        this.interactionStore = interactionStore;
        this.applicationLoginPolicyQuery = applicationLoginPolicyQuery;
        this.providerQuery = providerQuery;
        this.socialLoginRoute = socialLoginRoute;
        this.stateIndex = stateIndex;
        this.socialLoginFlow = socialLoginFlow;
        this.userDetailsService = userDetailsService;
        this.socialCallbackUriFactory = socialCallbackUriFactory;
        this.pageUrlResolver = pageUrlResolver;
    }

    /**
     * 授权。
     *
     * @param request 请求参数
     * @return 字符串结果
     */
    public String authorize(AuthorizationInteractionSocialAuthorizeDTO request) {
        AuthorizationInteractionContext context = findActive(request.getInteractionId());
        if (context.step() != AuthorizationInteractionStep.LOGIN
                || StringUtils.isNotBlank(context.subject())
                || !StringUtils.equals(context.csrfToken(), request.getCsrfToken())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        LoginPolicySnapshot policy = trustedApplication(context);
        if (!containsSocial(policy.getEnabledLoginMethods())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        AuthorizationSocialProviderSnapshot providerSnapshot = providerQuery
                .findEnabledByProviderId(request.getProviderId())
                .filter(item -> policy.getTenantId().equals(item.getTenantId()))
                .orElseThrow(AuthorizationInteractionException::socialProviderNotFound);
        SocialLoginProvider provider = interactionProvider(providerSnapshot.getProvider());
        // state 由 SparkIAM 框架生成；Apollo 只保存 state 与交互的服务端关联
        String authorizationUrl = socialLoginRoute.beginAuthorization(provider,
                new SocialLoginRequest(provider.providerId(), null,
                        providerSnapshot.getAllowedScopes(), Collections.emptyMap()));
        String state = queryParameter(authorizationUrl, "state");
        if (StringUtils.isBlank(state)) {
            throw new IllegalStateException("Social authorization URL does not contain framework state");
        }
        stateIndex.save(state, context.interactionId(), SOCIAL_STATE_TTL);
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(SocialInteractionState.ATTRIBUTE, state);
        attributes.put(SOCIAL_PROVIDER, provider.providerId());
        interactionStore.save(context.withAttributes(attributes));
        return authorizationUrl;
    }

    /**
     * 读取 URL 查询参数
     *
     * @param url  URL
     * @param name 参数名
     * @return 参数值；不存在时返回 null
     */
    private static String queryParameter(String url, String name) {
        int queryStart = url.indexOf('?');
        if (queryStart < 0) {
            return null;
        }
        for (String pair : url.substring(queryStart + 1).split("&")) {
            int separator = pair.indexOf('=');
            if (separator > 0 && name.equals(pair.substring(0, separator))) {
                return pair.substring(separator + 1);
            }
        }
        return null;
    }

    /**
     * 回调。
     *
     * @param interactionId        交互ID
     * @param state                state参数
     * @param code                 编码参数
     * @param error                错误参数
     * @param errorDescription     错误Description参数
     * @param additionalParameters additional参数参数
     * @return 处理结果
     */
    public SocialInteractionCallbackResult callback(String interactionId,
                                                    String state,
                                                    String code,
                                                    String error,
                                                    String errorDescription,
                                                    Map<String, String> additionalParameters) {

        AuthorizationInteractionContext context = findActive(interactionId);
        if (!SocialInteractionState.matches(context.attributes(), state)
                || context.step() != AuthorizationInteractionStep.LOGIN || StringUtils.isNotBlank(context.subject())) {
            throw AuthorizationInteractionException.invalidRequest();
        }
        String providerId = String.valueOf(context.attributes().get(SOCIAL_PROVIDER));
        LoginPolicySnapshot policy = trustedApplication(context);
        boolean checked = providerQuery.checkExistByProviderId(providerId, policy.getTenantId());
        if (!checked) {
            throw AuthorizationInteractionException.socialProviderNotFound();
        }
        AuthorizationInteractionContext consumed = interactionStore.consume(interactionId)
                .orElseThrow(AuthorizationInteractionException::interactionExpiredOrConsumed);
        try {
            if (StringUtils.isNotBlank(error) || StringUtils.isBlank(code)) {
                return retry(consumed, "canceled");
            }
            // 上下文已在交互接口层（ApolloInteractionContextRunner）绑定一次；此处只消费，不再二次绑定。
            FlowResult flowResult = socialLoginFlow.execute(new SocialLoginAuthenticationRequest(
                    providerId,
                    OAuth2CallbackRequest.builder()
                            .code(code)
                            .state(state)
                            .error(error)
                            .errorDescription(errorDescription)
                            .additionalParameters(additionalParameters)
                            .build(),
                    context.originalRequest().clientId()));
            if (!(flowResult instanceof FlowResult.Completed)) {
                return retry(consumed, flowResult instanceof FlowResult.InteractionRequired
                        ? AuthorizationInteractionTypeValues.SOCIAL_BIND_REQUIRED : "failed");
            }
            AuthenticatedIdentity flowIdentity = ((FlowResult.Completed) flowResult).identity();
            if (!StringUtils.equals(flowIdentity.principal().tenantId(), policy.getTenantId().getValue())) {
                return retry(consumed, AuthorizationInteractionTypeValues.SOCIAL_BIND_REQUIRED);
            }
            AuthenticatedIdentity authenticatedIdentity;
            try {
                authenticatedIdentity = userDetailsService.loadBySubject(flowIdentity.principal().subject());
            } catch (UserIdentityNotFoundException exception) {
                throw AuthorizationInteractionException.identityUnresolved(exception.getMessage());
            }
            interactionStore.save(new AuthorizationInteractionContext(consumed.interactionId(),
                    consumed.originalRequest(), flowIdentity.principal().subject(), consumed.createdAt(),
                    consumed.expiresAt(), false, consumed.attributes()));
            return SocialInteractionCallbackResult.authenticated(loginLocation(consumed, "authenticated"), authenticatedIdentity);
        } catch (AuthorizationInteractionException exception) {
            if (OAuth2ErrorCodes.SOCIAL_BIND_REQUIRED.equals(exception.code())) {
                return retry(consumed, AuthorizationInteractionTypeValues.SOCIAL_BIND_REQUIRED);
            }
            throw exception;
        }
    }

    private SocialInteractionCallbackResult retry(AuthorizationInteractionContext consumed, String result) {
        Map<String, Object> retryAttributes = new LinkedHashMap<>(consumed.attributes());
        retryAttributes.remove(SocialInteractionState.ATTRIBUTE);
        retryAttributes.remove(SOCIAL_PROVIDER);
        interactionStore.save(new AuthorizationInteractionContext(consumed.interactionId(),
                consumed.originalRequest(), null, consumed.createdAt(), consumed.expiresAt(), false, retryAttributes));
        return SocialInteractionCallbackResult.retry(loginLocation(consumed, result));
    }

    private LoginPolicySnapshot trustedApplication(AuthorizationInteractionContext context) {
        return applicationLoginPolicyQuery.findByApplicationId(
                        ApplicationId.of(context.originalRequest().clientId()))
                .orElseThrow(AuthorizationInteractionException::recordNotFound);
    }

    private AuthorizationInteractionContext findActive(String interactionId) {
        return getAuthorizationInteractionContext(interactionId, interactionStore);
    }

    private boolean containsSocial(String methods) {
        if (StringUtils.isBlank(methods)) {
            return false;
        }
        for (String method : methods.split(",")) {
            if ("social".equalsIgnoreCase(method.trim())) {
                return true;
            }
        }
        return false;
    }

    private SocialLoginProvider interactionProvider(SocialLoginProvider provider) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (provider.providerMetadata() != null) {
            metadata.putAll(provider.providerMetadata());
        }
        metadata.put("redirect-uri", socialCallbackUriFactory.interactionCallbackUri());
        return new SocialLoginProvider(provider.providerId(), provider.displayName(), provider.authorizationEndpoint(),
                provider.tokenEndpoint(), provider.profileEndpoint(), metadata);
    }

    private String loginLocation(AuthorizationInteractionContext context, String socialResult) {
        String clientId = context.originalRequest().clientId();
        UriComponentsBuilder builder = UriComponentsBuilder.fromUri(pageUrlResolver.resolve(
                AuthorizationInteractionType.LOGIN_REQUIRED, clientId));
        return builder
                .queryParam("interaction_id", context.interactionId())
                .queryParam("csrf_token", context.csrfToken())
                .queryParam("social_result", socialResult)
                .build().encode().toUriString();
    }
}
