package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow.oauth2;

import com.github.sparkzxl.iam.flow.builtin.LocalIdentityRequiredTask;
import com.github.sparkzxl.iam.flow.task.FlowTask;
import com.github.sparkzxl.iam.oauth2.client.evidence.ExternalLoginEvidenceStore;
import com.github.sparkzxl.iam.oauth2.client.flow.builtin.AuthorizedClientPersistTask;
import com.github.sparkzxl.iam.oauth2.client.flow.builtin.ClientLoginPolicyTask;
import com.github.sparkzxl.iam.oauth2.client.flow.builtin.LocalPrincipalMapTask;
import com.github.sparkzxl.iam.oauth2.client.flow.builtin.OAuth2UserInfoTask;
import com.github.sparkzxl.iam.oauth2.client.flow.builtin.RemoteProfileNormalizeTask;
import com.github.sparkzxl.iam.oauth2.client.flow.policy.OAuth2LoginPolicy;
import com.github.sparkzxl.iam.oauth2.client.flow.principal.OAuth2PrincipalMapper;
import com.github.sparkzxl.iam.oauth2.client.flow.profile.OAuth2ProfileNormalizer;
import com.github.sparkzxl.iam.oauth2.client.registration.OAuth2ClientRegistrationRepository;
import com.github.sparkzxl.iam.oauth2.client.token.OAuth2AuthorizedClientPersistence;
import com.github.sparkzxl.iam.oauth2.client.userinfo.OAuth2UserInfoClient;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.IamFeatureEnabled;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * O认证2客户端流程任务配置。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Configuration(proxyBeanMethods = false)
@IamFeatureEnabled("oauth2")
public class OAuth2ClientFlowTaskConfiguration {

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
     * OAuth2用户信息任务。
     *
     * @param registrationRepository 注册Repository参数
     * @param evidenceStore          evidenceStore参数
     * @param userInfoClient         用户信息客户端参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "oauth2UserInfoTask")
    public FlowTask oauth2UserInfoTask(
            OAuth2ClientRegistrationRepository registrationRepository,
            ExternalLoginEvidenceStore evidenceStore,
            OAuth2UserInfoClient userInfoClient) {
        return new OAuth2UserInfoTask(registrationRepository, evidenceStore, userInfoClient);
    }

    /**
     * remote资料Normalize任务。
     *
     * @param normalizer normalizer参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "remoteProfileNormalizeTask")
    public FlowTask remoteProfileNormalizeTask(OAuth2ProfileNormalizer normalizer) {
        return new RemoteProfileNormalizeTask(normalizer);
    }

    /**
     * local主体映射任务。
     *
     * @param principalMapper 主体Mapper参数
     * @param evidenceStore   evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "localPrincipalMapTask")
    public FlowTask localPrincipalMapTask(
            OAuth2PrincipalMapper principalMapper,
            ExternalLoginEvidenceStore evidenceStore) {
        return new LocalPrincipalMapTask(principalMapper, evidenceStore);
    }

    /**
     * 客户端登录策略任务。
     *
     * @param loginPolicy   登录策略参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "clientLoginPolicyTask")
    public FlowTask clientLoginPolicyTask(
            OAuth2LoginPolicy loginPolicy,
            ExternalLoginEvidenceStore evidenceStore) {
        return new ClientLoginPolicyTask(loginPolicy, evidenceStore);
    }

    /**
     * authorized客户端Persist任务。
     *
     * @param persistence   persistence参数
     * @param evidenceStore evidenceStore参数
     * @return 处理结果
     */
    @Bean
    @ConditionalOnMissingBean(name = "authorizedClientPersistTask")
    public FlowTask authorizedClientPersistTask(
            OAuth2AuthorizedClientPersistence persistence,
            ExternalLoginEvidenceStore evidenceStore) {
        return new AuthorizedClientPersistTask(persistence, evidenceStore);
    }
}
