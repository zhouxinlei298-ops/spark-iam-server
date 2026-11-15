package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oidc;

import com.github.sparkzxl.iam.flow.builtin.LocalIdentityRequiredTask;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2AuthorizedClientPersistence;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import com.github.sparkzxl.iam.oidc.client.flow.OidcPrincipalMapper;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcAuthorizedClientSaveTask;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcLoginPolicyTask;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcPrincipalMapTask;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcSessionOrTicketIssueTask;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcUserInfoTask;
import com.github.sparkzxl.iam.oidc.client.flow.builtin.OidcVerifiedClaimsTask;
import com.github.sparkzxl.iam.oidc.client.flow.policy.OidcLoginPolicy;
import com.github.sparkzxl.iam.oidc.client.flow.session.OidcSessionIssuer;
import com.github.sparkzxl.iam.oidc.client.userinfo.OidcUserInfoClient;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OIDC客户端登录流程任务配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration(proxyBeanMethods = false)
@IamFeatureEnabled("oidc")
public class OidcClientLoginFlowTaskConfiguration {

    /**
     * local身份必填任务。
     *
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "localIdentityRequiredTask")
    public FlowTask localIdentityRequiredTask() {
        return new LocalIdentityRequiredTask();
    }

    /**
     * OIDC用户信息任务。
     *
     * @param registrationRepository 注册Repository参数
     * @param evidenceStore          evidenceStore参数
     * @param userInfoClient         用户信息客户端参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcUserInfoTask")
    public FlowTask oidcUserInfoTask(
            OidcClientRegistrationRepository registrationRepository,
            ExternalLoginEvidenceStore evidenceStore,
            OidcUserInfoClient userInfoClient) {
        return new OidcUserInfoTask(registrationRepository, evidenceStore, userInfoClient);
    }

    /**
     * OIDCVerified声明任务。
     *
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcVerifiedClaimsTask")
    public FlowTask oidcVerifiedClaimsTask(ExternalLoginEvidenceStore evidenceStore) {
        return new OidcVerifiedClaimsTask(evidenceStore);
    }

    /**
     * OIDC主体映射任务。
     *
     * @param principalMapper 主体Mapper参数
     * @param evidenceStore   evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcPrincipalMapTask")
    public FlowTask oidcPrincipalMapTask(
            OidcPrincipalMapper principalMapper,
            ExternalLoginEvidenceStore evidenceStore) {
        return new OidcPrincipalMapTask(principalMapper, evidenceStore);
    }

    /**
     * OIDC登录策略任务。
     *
     * @param loginPolicy   登录策略参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcLoginPolicyTask")
    public FlowTask oidcLoginPolicyTask(
            OidcLoginPolicy loginPolicy,
            ExternalLoginEvidenceStore evidenceStore) {
        return new OidcLoginPolicyTask(loginPolicy, evidenceStore);
    }

    /**
     * OIDCAuthorized客户端Save任务。
     *
     * @param persistence   persistence参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcAuthorizedClientSaveTask")
    public FlowTask oidcAuthorizedClientSaveTask(
            OAuth2AuthorizedClientPersistence persistence,
            ExternalLoginEvidenceStore evidenceStore) {
        return new OidcAuthorizedClientSaveTask(persistence, evidenceStore);
    }

    /**
     * OIDC会话OrTicket签发任务。
     *
     * @param sessionIssuer 会话Issuer参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oidcSessionOrTicketIssueTask")
    public FlowTask oidcSessionOrTicketIssueTask(
            OidcSessionIssuer sessionIssuer,
            ExternalLoginEvidenceStore evidenceStore) {
        return new OidcSessionOrTicketIssueTask(sessionIssuer, evidenceStore);
    }
}
