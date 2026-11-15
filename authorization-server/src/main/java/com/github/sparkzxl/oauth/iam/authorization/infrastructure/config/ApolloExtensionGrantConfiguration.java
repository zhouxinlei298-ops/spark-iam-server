package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import com.github.sparkzxl.iam.social.ticket.SocialLoginTicketExchanger;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityFacade;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationCaGrantHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationPasswordGrantHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationSocialLoginTicketGrantHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloFlowResumePolicyGuard;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 扩展 grant 装配：只注册显式声明的扩展 grant handler，由客户端策略决定是否可用。
 * </p>
 *
 * <p>命名统一为 {@code Apollo*}：本包内全部是 Apollo 侧的协议装配类，{@code SparkIam*} 前缀会与
 * spark-iam 框架自身的装配混淆。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 15:30:00
 */
@Configuration
@IamFeatureEnabled("authorization-server")
public class ApolloExtensionGrantConfiguration {

    /**
     * extension密码登录授权许可流程。
     *
     * @param credentialVerificationAuthenticator 凭证VerificationAuthenticator参数
     * @param loginAuditApplicationService        登录审计应用服务参数
     * @param flowResumePolicyGuard               流程恢复策略防护参数
     * @param verificationMethodResolver          verificationMethod解析器参数
     * @return 处理结果
     */
    @Bean
    public ExtensionAuthorizationGrantHandler extensionPasswordLoginGrantFlow(
            CredentialVerificationAuthenticator credentialVerificationAuthenticator,
            LoginAuditApplicationService loginAuditApplicationService,
            ApolloFlowResumePolicyGuard flowResumePolicyGuard,
            VerificationMethodResolver verificationMethodResolver) {
        return new ExtensionAuthorizationPasswordGrantHandler(credentialVerificationAuthenticator, loginAuditApplicationService,
                flowResumePolicyGuard, verificationMethodResolver);
    }

    /**
     * extensionCA登录授权许可流程。
     *
     * @param caIdentityFacade             CA身份Facade参数
     * @param loginAuditApplicationService 登录审计应用服务参数
     * @return 处理结果
     */
    @Bean
    public ExtensionAuthorizationGrantHandler extensionCaLoginGrantFlow(
            CaIdentityFacade caIdentityFacade,
            LoginAuditApplicationService loginAuditApplicationService) {
        return new ExtensionAuthorizationCaGrantHandler(caIdentityFacade, loginAuditApplicationService);
    }

    /**
     * 社交登录Ticket授权许可流程。
     *
     * @param ticketExchanger              ticketExchanger参数
     * @param userIdentityQuery            用户身份查询条件
     * @param loginAuditApplicationService 登录审计应用服务参数
     * @return 处理结果
     */
    @Bean
    @IamFeatureEnabled(value = "social", enabledProperty = "ticket.enabled")
    public ExtensionAuthorizationGrantHandler socialLoginTicketGrantFlow(
            SocialLoginTicketExchanger ticketExchanger, UserIdentityQuery userIdentityQuery,
            LoginAuditApplicationService loginAuditApplicationService) {
        return new ExtensionAuthorizationSocialLoginTicketGrantHandler(ticketExchanger, userIdentityQuery, loginAuditApplicationService);
    }
}
