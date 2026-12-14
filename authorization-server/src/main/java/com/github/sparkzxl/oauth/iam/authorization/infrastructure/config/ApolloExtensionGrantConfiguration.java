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
     * <p>Password Grant 属于 AGENTS.md 约束的迁移兼容能力，不得用于新客户端：按 AGENTS.md
     * 「开关治理」归类为装配期层级门控（启动期决定是否装配该 {@code spark-iam.authorization-server}
     * 子能力，运行期不变化，与 {@code social.ticket.enabled} 先例同型）。特性层缺失即禁用
     * （框架 {@code IamFeatureEnabledRule} 对 {@code enabledProperty} 缺省取 {@code false}），
     * 三环境 YAML 显式登记现网值 {@code spark-iam.authorization-server.extension-password.enabled=true}，
     * 止血时可切 {@code false} 并重启生效。存量使用方白名单与退出计划见 018 计划。</p>
     *
     * @param credentialVerificationAuthenticator 凭证VerificationAuthenticator参数
     * @param loginAuditApplicationService        登录审计应用服务参数
     * @param flowResumePolicyGuard               流程恢复策略防护参数
     * @param verificationMethodResolver          verificationMethod解析器参数
     * @return 处理结果
     */
    @Bean
    @IamFeatureEnabled(value = "authorization-server", enabledProperty = "extension-password.enabled")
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
