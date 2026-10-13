package org.apollo.oauth.administration.application.infrastructure.adapter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientPolicyRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientScopeRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientSecretRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientPolicy;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientScope;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientSecret;
import org.apollo.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.apollo.oauth.administration.shared.contract.application.RegisteredClientSnapshotQuery;
import org.apollo.oauth.sharedkernel.application.ApplicationId;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 数据库Registered客户端快照查询适配器。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class DatabaseRegisteredClientSnapshotQueryAdapter implements RegisteredClientSnapshotQuery {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final ApplicationRepository applicationRepository;
    private final ApplicationClientRepository applicationClientRepository;
    private final ApplicationClientScopeRepository applicationClientScopeRepository;
    private final ApplicationClientSecretRepository applicationClientSecretRepository;
    private final ApplicationClientPolicyRepository applicationClientPolicyRepository;

    /**
     * DatabaseRegisteredClientSnapshotQueryAdapter构造器。
     *
     * @param applicationRepository             应用Repository参数
     * @param applicationClientRepository       应用客户端Repository参数
     * @param applicationClientScopeRepository  应用客户端作用域Repository参数
     * @param applicationClientSecretRepository 应用客户端密钥Repository参数
     * @param applicationClientPolicyRepository 应用客户端策略Repository参数
     */
    public DatabaseRegisteredClientSnapshotQueryAdapter(ApplicationRepository applicationRepository,
                                                        ApplicationClientRepository applicationClientRepository,
                                                        ApplicationClientScopeRepository applicationClientScopeRepository,
                                                        ApplicationClientSecretRepository applicationClientSecretRepository,
                                                        ApplicationClientPolicyRepository applicationClientPolicyRepository) {
        this.applicationRepository = applicationRepository;
        this.applicationClientRepository = applicationClientRepository;
        this.applicationClientScopeRepository = applicationClientScopeRepository;
        this.applicationClientSecretRepository = applicationClientSecretRepository;
        this.applicationClientPolicyRepository = applicationClientPolicyRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<RegisteredClientSnapshot> findByApplicationId(ApplicationId applicationId) {
        if (applicationId == null) {
            return Optional.empty();
        }
        Application application = applicationRepository.getByAppId(applicationId.getValue());
        if (application == null || StringUtils.isBlank(application.getTenantId())) {
            return Optional.empty();
        }
        ApplicationClient client = applicationClientRepository.getByAppIdForProtocol(application.getAppId());
        if (client == null || !StringUtils.equals(application.getTenantId(), client.getTenantId())) {
            return Optional.empty();
        }
        ApplicationClientPolicy policy = applicationClientPolicyRepository.getByAppIdForProtocol(application.getAppId());
        if (policy != null && !StringUtils.equals(application.getTenantId(), policy.getTenantId())) {
            return Optional.empty();
        }
        if (policy != null && StringUtils.isNotBlank(policy.getTokenEndpointAuthMethod())
                && !isSupportedTokenEndpointAuthMethod(policy.getTokenEndpointAuthMethod())) {
            return Optional.empty();
        }
        Map<String, Object> jwks = jwks(policy);
        if (jwks == null) {
            return Optional.empty();
        }
        Map<String, Integer> acrLoaMap = acrLoaMap(policy);
        if (acrLoaMap == null) {
            return Optional.empty();
        }
        Set<String> verifiers = verifiers(application);
        return Optional.of(RegisteredClientSnapshot.builder()
                .applicationId(ApplicationId.of(application.getAppId()))
                .tenantId(TenantId.of(application.getTenantId()))
                .registrationId(application.getId() == null ? null : String.valueOf(application.getId()))
                .applicationName(application.getAppName())
                .applicationType(application.getAppType())
                .clientUri(application.getAppUrl())
                .logoUri(application.getIcon())
                .description(application.getDescribe())
                .applicationEnabled(Boolean.TRUE.equals(application.getStatus()))
                .clientEnabled(Boolean.TRUE.equals(client.getAvailable()))
                .clientCredentialConfigured(!verifiers.isEmpty())
                .clientCredentialVerifier(firstOrNull(verifiers))
                .clientCredentialVerifiers(verifiers)
                .grantTypes(values(client.getGrantTypes()))
                .responseTypes(values(client.getResponseTypes()))
                .redirectUris(values(client.getRedirectUri()))
                .postLogoutRedirectUris(values(client.getLogoutRedirectUri()))
                .scopes(scopes(application))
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
                .acrLoaMap(acrLoaMap)
                .build());
    }

    /**
     * 解析客户端自定义 ACR → LoA 映射。
     *
     * <p>JSON 非法时返回 {@code null}，调用方据此拒绝该客户端，避免把配置错误当成"无映射"
     * 而静默放宽强度判定。</p>
     *
     * @param policy 客户端策略；可为 null
     * @return URN → LoA 秩映射；无配置返回空映射，JSON 非法返回 null
     */
    private Map<String, Integer> acrLoaMap(ApplicationClientPolicy policy) {
        if (policy == null || StringUtils.isBlank(policy.getAcrLoaMap())) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Integer> parsed = OBJECT_MAPPER.readValue(policy.getAcrLoaMap(),
                    new TypeReference<Map<String, Integer>>() {
                    });
            if (parsed == null) {
                return Collections.emptyMap();
            }
            for (Map.Entry<String, Integer> entry : parsed.entrySet()) {
                if (entry.getKey() == null || entry.getKey().trim().isEmpty()
                        || entry.getValue() == null || entry.getValue() < 0) {
                    return null;
                }
            }
            return parsed;
        } catch (RuntimeException | java.io.IOException invalidMapping) {
            return null;
        }
    }

    private Set<String> scopes(Application application) {
        Set<String> values = new LinkedHashSet<>();
        for (ApplicationClientScope scope : applicationClientScopeRepository.listByAppIdForProtocol(application.getAppId())) {
            if (StringUtils.equals(application.getTenantId(), scope.getTenantId()) && StringUtils.isNotBlank(scope.getScopeCode())) {
                values.add(scope.getScopeCode().trim());
            }
        }
        return values;
    }

    private Set<String> verifiers(Application application) {
        Set<String> values = new LinkedHashSet<>();
        for (ApplicationClientSecret secret : applicationClientSecretRepository
                .listUsableByAppIdForProtocol(application.getAppId(), LocalDateTime.now())) {
            if (StringUtils.equals(application.getTenantId(), secret.getTenantId())
                    && StringUtils.isNotBlank(secret.getSecretHash())) {
                values.add(secret.getSecretHash());
            }
        }
        return values;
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

    private String firstOrNull(Set<String> values) {
        return values.isEmpty() ? null : values.iterator().next();
    }

    private Long toLong(Integer value) {
        return value == null ? null : value.longValue();
    }

    private Map<String, Object> jwks(ApplicationClientPolicy policy) {
        if (policy == null) {
            return Collections.emptyMap();
        }
        // 远程 jwks_uri 现在由 SSRF 防护的获取器在运行时解析；此处仅落库内联公钥，因此 jwks 缺失不再作为失败关闭信号。
        if (StringUtils.isBlank(policy.getJwks())) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Object> parsed = OBJECT_MAPPER.readValue(policy.getJwks(),
                    new TypeReference<Map<String, Object>>() {
                    });
            Object keys = parsed.get("keys");
            if (!(keys instanceof List) || ((List<?>) keys).isEmpty()) {
                return null;
            }
            for (Object key : (List<?>) keys) {
                if (!(key instanceof Map)) {
                    return null;
                }
                Map<?, ?> parameters = (Map<?, ?>) key;
                if (!parameters.containsKey("kty") || hasPrivateParameter(parameters)) {
                    return null;
                }
            }
            return parsed;
        } catch (Exception exception) {
            return null;
        }
    }

    private boolean hasPrivateParameter(Map<?, ?> parameters) {
        for (String privateParameter : Arrays.asList("d", "p", "q", "dp", "dq", "qi", "oth", "k")) {
            if (parameters.containsKey(privateParameter)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSupportedTokenEndpointAuthMethod(String value) {
        return OAuth2ClientAuthenticationMethods.CLIENT_SECRET_POST.equalsIgnoreCase(value)
                || OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT.equalsIgnoreCase(value);
    }
}
