package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.Singular;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;

/**
 * Registered客户端快照。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class RegisteredClientSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    @NonNull
    private final ApplicationId applicationId;
    @NonNull
    private final TenantId tenantId;
    private final String registrationId;
    private final String applicationName;
    private final String applicationType;
    private final String clientUri;
    private final String logoUri;
    private final String description;
    private final boolean applicationEnabled;
    private final boolean clientEnabled;
    private final boolean clientCredentialConfigured;
    private final String clientCredentialVerifier;
    @Singular("clientCredentialVerifierItem")
    private final Set<String> clientCredentialVerifiers;
    @Singular
    private final Set<String> grantTypes;
    @Singular
    private final Set<String> responseTypes;
    @Singular("redirectUri")
    private final Set<String> redirectUris;
    @Singular("postLogoutRedirectUri")
    private final Set<String> postLogoutRedirectUris;
    @Singular("scope")
    private final Set<String> scopes;
    /**
     * 该应用已绑定的资源受众标识（RFC 8707 resource）。
     *
     * <p>来源是服务端资源目录与应用绑定，不是请求参数：前端只能在管理面读取目录后按绑定发起，
     * 运行期请求里的 {@code resource} 必须命中该集合，否则 {@code invalid_target}。
     * 没有绑定（含尚未执行 profile 种子脚本的部署）时为空集合，表示"该客户端不得指定 resource"，
     * 不会因此拒绝客户端本身。</p>
     */
    @Singular("resourceIndicator")
    private final Set<String> resourceIndicators;
    private final boolean pkceRequired;
    private final String codeChallengeMethod;
    private final Long authorizationCodeTtlSeconds;
    private final Long accessTokenTtlSeconds;
    private final Long refreshTokenTtlSeconds;
    private final Long idTokenTtlSeconds;
    private final boolean autoApprove;
    private final String idTokenSignedResponseAlgorithm;
    private final String subjectType;
    private final String sectorIdentifierUri;
    private final String tokenEndpointAuthenticationSigningAlgorithm;
    private final String tokenEndpointAuthenticationMethod;
    private final String jwksUri;
    @Singular("jwk")
    private final Map<String, Object> jwks;
    private final Boolean requireAuthTime;
    private final Long defaultMaxAgeSeconds;
    @Singular
    private final Set<String> defaultAcrValues;
    /**
     * 客户端允许的最低 ACR；低于该等级的授权请求必须升级，不得静默降级。
     */
    private final String minimumAcrValue;
    /**
     * 客户端自定义 ACR → LoA 秩映射；未登记的自定义 URN 按"无法证明"处理。
     */
    @Singular("acrLoa")
    private final Map<String, Integer> acrLoaMap;

    /**
     * 获取 JWKS URI。
     *
     * @return 去除首尾空白后的 JWKS URI；未配置时为空
     */
    public String getJwksUri() {
        return jwksUri == null ? null : jwksUri.trim();
    }

    /**
     * 获取客户端允许的最低 ACR。
     *
     * @return 去除首尾空白后的 ACR URN；未配置时为空
     */
    public String getMinimumAcrValue() {
        return minimumAcrValue == null || minimumAcrValue.trim().isEmpty()
                ? null : minimumAcrValue.trim();
    }

    /**
     * 获取客户端自定义 ACR → LoA 映射。
     *
     * @return 不可变映射；URN 为空或秩为负的条目被忽略
     */
    public Map<String, Integer> getAcrLoaMap() {
        return immutableLoaMap(acrLoaMap);
    }

    /**
     * 复制客户端自定义 ACR → LoA 映射并拒绝非法条目。
     *
     * @param values 客户端自定义映射；可为 null
     * @return 不可变映射；URN 为空或秩为负的条目直接忽略
     */
    private static Map<String, Integer> immutableLoaMap(Map<String, Integer> values) {
        if (values == null || values.isEmpty()) {
            return java.util.Collections.emptyMap();
        }
        Map<String, Integer> result = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : values.entrySet()) {
            if (entry.getKey() == null || entry.getKey().trim().isEmpty()
                    || entry.getValue() == null || entry.getValue() < 0) {
                continue;
            }
            result.put(entry.getKey().trim(), entry.getValue());
        }
        return java.util.Collections.unmodifiableMap(result);
    }
}
