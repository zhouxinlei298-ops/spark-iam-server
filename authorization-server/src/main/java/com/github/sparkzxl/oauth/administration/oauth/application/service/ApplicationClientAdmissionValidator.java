package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.support.ArgumentException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.springframework.stereotype.Service;

/**
 * 应用客户端Admission校验器。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Service
public class ApplicationClientAdmissionValidator {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final ApolloClientSpecification specification;
    private final ApplicationClientSecretRepository applicationClientSecretRepository;
    private final ApplicationClientPolicyRepository applicationClientPolicyRepository;

    /**
     * ApplicationClientAdmissionValidator构造器。
     *
     * @param specification                     specification参数
     * @param applicationClientSecretRepository 应用客户端密钥Repository参数
     * @param applicationClientPolicyRepository 应用客户端策略Repository参数
     */
    public ApplicationClientAdmissionValidator(ApolloClientSpecification specification,
                                               ApplicationClientSecretRepository applicationClientSecretRepository,
                                               ApplicationClientPolicyRepository applicationClientPolicyRepository) {
        this.specification = specification;
        this.applicationClientSecretRepository = applicationClientSecretRepository;
        this.applicationClientPolicyRepository = applicationClientPolicyRepository;
    }

    /**
     * 校验Persisted。
     *
     * @param application 应用参数
     * @param client      客户端参数
     */
    public void validatePersisted(Application application, ApplicationClient client) {
        validatePersisted(application, client,
                applicationClientPolicyRepository.getByAppIdForProtocol(application.getAppId()));
    }

    /**
     * 校验Persisted。
     *
     * @param application 应用参数
     * @param client      客户端参数
     * @param policy      策略参数
     */
    public void validatePersisted(Application application, ApplicationClient client,
                                  ApplicationClientPolicy policy) {
        validate(application, client, policy, usableVerifiers(application));
    }

    /**
     * 校验。
     *
     * @param application 应用参数
     * @param client      客户端参数
     * @param policy      策略参数
     * @param verifiers   校验器参数
     */
    public void validate(Application application, ApplicationClient client,
                         ApplicationClientPolicy policy, Set<String> verifiers) {
        Optional<String> rejection = rejectionReason(application, client, policy, verifiers);
        if (rejection.isPresent()) {
            // 准入拒绝是面向接入方的业务文案，必须走 ArgumentException（BaseException）保留消息；
            // 裸 IllegalArgumentException 会被 WebExceptionCodeRegistration 注册为 A0415「参数校验失败」，丢失拒绝原因。
            throw new ArgumentException("客户端协议配置不符合SparkIAM准入规则: " + rejection.get());
        }
    }

    /**
     * 返回运行期同一套准入规则的拒绝原因，供运维体检复用。
     *
     * <p>体检必须复用这里构建的快照与 {@link ApolloClientSpecification}，不得在服务端另写第二套判定。</p>
     *
     * @param application 应用
     * @param client      客户端配置
     * @return 拒绝原因；通过准入时为空
     */
    public Optional<String> rejectionReason(Application application, ApplicationClient client) {
        return rejectionReason(application, client,
                applicationClientPolicyRepository.getByAppIdForProtocol(application.getAppId()),
                usableVerifiers(application));
    }

    private Optional<String> rejectionReason(Application application, ApplicationClient client,
                                             ApplicationClientPolicy policy, Set<String> verifiers) {
        Optional<Map<String, Object>> jwks = jwks(policy);
        if (!jwks.isPresent()) {
            return Optional.of("client JWKS is not valid JSON");
        }
        return specification.rejectionReason(snapshot(application, client, policy, verifiers, jwks.get()));
    }

    private RegisteredClientSnapshot snapshot(Application application, ApplicationClient client,
                                              ApplicationClientPolicy policy, Set<String> verifiers,
                                              Map<String, Object> jwks) {
        Set<String> normalizedVerifiers = values(verifiers == null ? null : StringUtils.join(verifiers, ' '));
        // 管理准入也不消费旧客户端TTL列；有效策略由sys_application_token_policy解析。
        return RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of(application.getAppId()))
                .tenantId(TenantId.of(application.getTenantId()))
                .registrationId(client.getId() == null ? null : String.valueOf(client.getId()))
                .applicationName(application.getAppName())
                .applicationType(application.getAppType())
                .clientUri(application.getAppUrl())
                .logoUri(application.getIcon())
                .description(application.getDescribe())
                .applicationEnabled(Boolean.TRUE.equals(application.getStatus()))
                .clientEnabled(Boolean.TRUE.equals(client.getAvailable()))
                .clientCredentialConfigured(!normalizedVerifiers.isEmpty())
                .clientCredentialVerifier(normalizedVerifiers.isEmpty()
                        ? null : normalizedVerifiers.iterator().next())
                .clientCredentialVerifiers(normalizedVerifiers)
                .grantTypes(values(client.getGrantTypes()))
                .responseTypes(values(client.getResponseTypes()))
                .redirectUris(values(client.getRedirectUri()))
                .postLogoutRedirectUris(values(client.getLogoutRedirectUri()))
                .scopes(scopes(client))
                .pkceRequired(Boolean.TRUE.equals(client.getEnablePkce()))
                .codeChallengeMethod(client.getCodeChallengeMethod())
                .autoApprove(Boolean.TRUE.equals(client.getAutoApprove()))
                .idTokenSignedResponseAlgorithm(policy == null ? null : policy.getIdTokenSignedResponseAlg())
                .subjectType(policy == null ? null : policy.getSubjectType())
                .sectorIdentifierUri(policy == null ? null : policy.getSectorIdentifierUri())
                .tokenEndpointAuthenticationSigningAlgorithm(
                        policy == null ? null : policy.getTokenEndpointAuthSigningAlg())
                .tokenEndpointAuthenticationMethod(policy == null ? null : policy.getTokenEndpointAuthMethod())
                .jwksUri(policy == null ? null : policy.getJwksUri())
                .jwks(jwks)
                .requireAuthTime(policy == null ? null : policy.getRequireAuthTime())
                .defaultMaxAgeSeconds(policy == null ? null : toLong(policy.getDefaultMaxAgeSeconds()))
                .defaultAcrValues(policy == null ? Collections.emptySet() : values(policy.getDefaultAcrValues()))
                .minimumAcrValue(policy == null ? null : policy.getMinimumAcrValue())
                .build();
    }

    private Set<String> usableVerifiers(Application application) {
        if (application == null || StringUtils.isBlank(application.getAppId())) {
            return Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        for (ApplicationClientSecret secret : applicationClientSecretRepository
                .listUsableByAppIdForProtocol(application.getAppId(), LocalDateTime.now())) {
            if (secret != null && StringUtils.isNotBlank(secret.getSecretHash())) {
                values.add(secret.getSecretHash());
            }
        }
        return values;
    }

    private Set<String> scopes(ApplicationClient client) {
        return values(client.getScopes());
    }

    private Set<String> values(String source) {
        if (StringUtils.isBlank(source)) {
            return Collections.emptySet();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String value : source.split("[\\s,]+")) {
            if (StringUtils.isNotBlank(value)) {
                values.add(value.trim());
            }
        }
        return values;
    }

    private Optional<Map<String, Object>> jwks(ApplicationClientPolicy policy) {
        if (policy == null || StringUtils.isBlank(policy.getJwks())) {
            return Optional.of(Collections.emptyMap());
        }
        try {
            return Optional.of(OBJECT_MAPPER.readValue(policy.getJwks(), new TypeReference<Map<String, Object>>() {
            }));
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    private Long toLong(Integer value) {
        return value == null ? null : value.longValue();
    }
}
