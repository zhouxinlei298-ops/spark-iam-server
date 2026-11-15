package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2PkceMethods;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.token.ClientTokenPolicyOverride;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredClientSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Registered客户端快照Assembler。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RegisteredClientSnapshotAssembler {

    private final ApolloClientSpecification specification;
    private final ApolloTokenPolicyAdapter tokenPolicyAdapter;
    private final ClientTenantAdapter tenantIdAdapter;

    /**
     * RegisteredClientSnapshotAssembler构造器。
     *
     * @param specification      specification参数
     * @param tokenPolicyAdapter 令牌策略适配器参数
     * @param tenantIdAdapter    租户ID适配器参数
     */
    public RegisteredClientSnapshotAssembler(ApolloClientSpecification specification,
                                             ApolloTokenPolicyAdapter tokenPolicyAdapter,
                                             ClientTenantAdapter tenantIdAdapter) {
        this.specification = specification;
        this.tokenPolicyAdapter = tokenPolicyAdapter;
        this.tenantIdAdapter = tenantIdAdapter;
    }

    /**
     * 装配。
     *
     * @param snapshot 快照参数
     * @return 处理结果
     */
    public AssemblyResult assemble(RegisteredClientSnapshot snapshot) {
        return assemble(snapshot, true);
    }

    /**
     * 组装客户端，并显式控制是否生效客户端最低 ACR。
     *
     * <p>灰度未命中时传 {@code false}：最低 ACR 与自定义 ACR→LoA 映射都被忽略
     * （保持存量行为，只用内置等级），但客户端其余策略不变。</p>
     *
     * @param snapshot          Apollo 可信快照
     * @param enforceMinimumAcr 是否强制执行 minimum_acr_value 与 acr_loa_map
     * @return 组装结果
     */
    public AssemblyResult assemble(RegisteredClientSnapshot snapshot, boolean enforceMinimumAcr) {
        Optional<String> rejection = specification.rejectionReason(snapshot);
        return rejection.map(AssemblyResult::rejected)
                .orElseGet(() -> AssemblyResult.accepted(client(snapshot, enforceMinimumAcr)));
    }

    private RegisteredClient client(RegisteredClientSnapshot snapshot, boolean enforceMinimumAcr) {
        ClientTokenPolicyOverride policyOverride = tokenPolicyAdapter.toOverride(snapshot);
        ClientTenantAdapter.ClientTenantContext tenantId = tenantIdAdapter.toTenantContext(snapshot);
        Set<OAuth2Grant> grants = new LinkedHashSet<>();
        for (String grant : specification.grants(snapshot)) {
            grants.add(OAuth2Grant.of(grant));
        }
        RegisteredClient.Builder builder = RegisteredClient.builder(snapshot.getApplicationId().getValue())
                .id(snapshot.getApplicationId().getValue())
                .clientName(snapshot.getApplicationName())
                .clientUri(snapshot.getClientUri())
                .logoUri(snapshot.getLogoUri())
                .description(snapshot.getDescription())
                .applicationType(specification.applicationType(snapshot))
                // spark-iam 的 siteDomain 无消费方；本仓不再透传（列已在 0035 删除）。
                .siteDomain(null)
                .redirectUris(snapshot.getRedirectUris())
                .postLogoutRedirectUris(snapshot.getPostLogoutRedirectUris())
                .scopes(snapshot.getScopes())
                // 资源受众来自服务端资源目录与应用绑定；空集合表示该客户端不得指定 resource。
                .resourceIndicators(snapshot.getResourceIndicators())
                .authorizationCodeTtl(policyOverride.authorizationCodeTtl())
                .accessTokenTtl(policyOverride.accessTokenTtl())
                .refreshTokenTtl(policyOverride.refreshTokenTtl())
                .idTokenTtl(policyOverride.idTokenTtl())
                .autoApprove(snapshot.isAutoApprove())
                .idTokenSignedResponseAlgorithm(snapshot.getIdTokenSignedResponseAlgorithm())
                .subjectType(snapshot.getSubjectType())
                .sectorIdentifierUri(snapshot.getSectorIdentifierUri())
                .tokenEndpointAuthenticationSigningAlgorithm(
                        snapshot.getTokenEndpointAuthenticationSigningAlgorithm())
                .jwks(snapshot.getJwks())
                .jwksUri(snapshot.getJwksUri())
                .requireAuthTime(snapshot.getRequireAuthTime())
                .defaultMaxAge(duration(snapshot.getDefaultMaxAgeSeconds()))
                .defaultAcrValues(snapshot.getDefaultAcrValues())
                .minimumAcrValue(enforceMinimumAcr ? snapshot.getMinimumAcrValue() : null)
                .acrLoaMap(enforceMinimumAcr ? snapshot.getAcrLoaMap() : null)
                .enabled(true)
                .attributes(tenantId.attributes())
                .grantTypes(grants)
                .responseTypes(snapshot.getResponseTypes());
        if (specification.isPublicApplication(snapshot)) {
            return builder
                    .clientSecretHashes(Collections.emptySet())
                    .clientAuthenticationMethod(OAuth2ClientAuthenticationMethods.NONE)
                    .requirePkce(Boolean.TRUE)
                    .codeChallengeMethods(Collections.singleton(OAuth2PkceMethods.S256))
                    .build();
        }
        boolean requirePkce = snapshot.isPkceRequired();
        return builder
                .clientSecretHashes(snapshot.getClientCredentialVerifiers())
                .clientAuthenticationMethod(specification.clientAuthenticationMethod(snapshot))
                .requirePkce(requirePkce)
                .codeChallengeMethods(requirePkce
                        ? Collections.singleton(OAuth2PkceMethods.S256)
                        : Collections.emptySet())
                .build();
    }

    private Duration duration(Long seconds) {
        return seconds == null ? null : Duration.ofSeconds(seconds);
    }

    /**
     * Assembly结果。
     *
     * @author zhouxinlei
     * @since 2026-09-05
     */
    public static final class AssemblyResult {
        private final RegisteredClient client;
        private final String rejectionReason;

        private AssemblyResult(RegisteredClient client, String rejectionReason) {
            this.client = client;
            this.rejectionReason = rejectionReason;
        }

        /**
         * 已接受。
         *
         * @param client 客户端参数
         * @return 处理结果
         */
        public static AssemblyResult accepted(RegisteredClient client) {
            return new AssemblyResult(client, null);
        }

        /**
         * 已拒绝。
         *
         * @param reason 原因参数
         * @return 处理结果
         */
        public static AssemblyResult rejected(String reason) {
            return new AssemblyResult(null, reason);
        }

        /**
         * 客户端。
         *
         * @return 查询结果，可能为空
         */
        public Optional<RegisteredClient> client() {
            return Optional.ofNullable(client);
        }

        /**
         * rejection原因。
         *
         * @return 查询结果，可能为空
         */
        public Optional<String> rejectionReason() {
            return Optional.ofNullable(rejectionReason);
        }
    }
}
