package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.authentication.*;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.flow.FlowResult;
import com.github.sparkzxl.iam.social.flow.SocialLoginFlow;
import com.github.sparkzxl.iam.social.flow.SocialProtocolCompletion;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.AuthenticationEvidenceFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将已完成第三方协议校验的 Social callback 收敛到统一认证 Flow。
 * </p>
 *
 * <p>Social Login Flow 按需解析：处理器本身是认证方法注册表的组成部分，注册表在 Flow 任务注册表构建期
 * 就会被实例化。若在此处强依赖 {@code SocialLoginFlow}，会与 {@code FlowEngine} →
 * {@code FlowTaskRegistry} 形成构造期 Bean 循环；改到实际处理请求时解析，行为不变。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 09:45:00
 */
@Component
@IamFeatureEnabled("social")
public final class ApolloSocialAuthenticationMethodHandler implements SocialAuthenticationMethodHandler {

    private final ObjectProvider<SocialLoginFlow> socialLoginFlowProvider;
    private final ApplicationLoginRestrictionQuery loginRestrictionQuery;

    /**
     * ApolloSocialAuthenticationMethodHandler构造器。
     *
     * @param socialLoginFlowProvider 社交登录流程提供方参数
     * @param loginRestrictionQuery 应用登录准入查询
     */
    public ApolloSocialAuthenticationMethodHandler(ObjectProvider<SocialLoginFlow> socialLoginFlowProvider,
                                                   ApplicationLoginRestrictionQuery loginRestrictionQuery) {
        this.socialLoginFlowProvider = socialLoginFlowProvider;
        this.loginRestrictionQuery = loginRestrictionQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationMethodDescriptor descriptor() {
        return new AuthenticationMethodDescriptor(AuthenticationMethod.SOCIAL,
                AuthenticationInteractionMode.REDIRECT_CALLBACK, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticationResult authenticate(AuthenticationRequest request) {
        if (!(request.command() instanceof AuthenticationCommand.Complete)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "social authentication requires completion command");
        }
        AuthenticationCommand.Complete command = (AuthenticationCommand.Complete) request.command();
        if (!(command.proof() instanceof SocialAuthenticationProof)) {
            throw new IamException(OAuth2ErrorCodes.INVALID_REQUEST,
                    "social callback proof is required");
        }
        SocialAuthenticationProof proof = (SocialAuthenticationProof) command.proof();
        SocialLoginFlow socialLoginFlow = socialLoginFlowProvider.getObject();
        FlowResult result = socialLoginFlow.execute(new SocialProtocolCompletion(
                proof.providerId(), proof.externalSubject(), proof.callbackReference()));
        if (!(result instanceof FlowResult.Completed)) {
            if (result instanceof FlowResult.Failed) {
                FlowResult.Failed failed = (FlowResult.Failed) result;
                throw new IamException(failed.errorCode(), "social authentication failed");
            }
            throw new IamException(OAuth2ErrorCodes.SERVER_ERROR,
                    "social authentication did not establish identity");
        }
        AuthenticatedIdentity identity = ((FlowResult.Completed) result).identity();
        ApplicationLoginRestrictionGuard.requireAllowed(loginRestrictionQuery, request, identity);
        return new AuthenticationResult(identity, AuthenticationEvidenceFactory.social(
                identity, request.tenantId(), request.clientId(), request.now()));
    }
}
