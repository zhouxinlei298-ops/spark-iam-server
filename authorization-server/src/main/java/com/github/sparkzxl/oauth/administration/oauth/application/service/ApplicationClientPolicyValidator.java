package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApolloClientSpecification;

/**
 * 应用客户端策略校验器。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
final class ApplicationClientPolicyValidator {

    private static final Set<String> AUTH_METHODS = new HashSet<>(Arrays.asList(
            OAuth2ClientAuthenticationMethods.CLIENT_SECRET_POST,
            OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT));
    private static final Set<String> SUBJECT_TYPES = new HashSet<>(Arrays.asList("public", "pairwise"));
    private static final Set<String> PRIVATE_JWK_PARAMETERS = new HashSet<>(
            Arrays.asList("d", "p", "q", "dp", "dq", "qi", "oth", "k"));

    private final ObjectMapper objectMapper;

    ApplicationClientPolicyValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    void validate(ApplicationClientPolicy policy) {
        validateAlgorithm(policy.getIdTokenSignedResponseAlg(), "ID Token签名算法");
        validateAlgorithm(policy.getTokenEndpointAuthSigningAlg(), "令牌端点签名算法");
        validateEnum(policy.getTokenEndpointAuthMethod(), AUTH_METHODS, "令牌端点认证方式");
        validateEnum(policy.getSubjectType(), SUBJECT_TYPES, "主体类型");
        validateHttpsUri(policy.getSectorIdentifierUri(), "sector identifier URI");
        validateHttpsUri(policy.getJwksUri(), "JWKS URI");
        ArgumentAssert.isTrue(StringUtils.isBlank(policy.getJwks()) || StringUtils.isBlank(policy.getJwksUri()),
                "jwks 与 jwks_uri 不能同时配置");
        validatePublicJwks(policy.getJwks());
        ArgumentAssert.isTrue(policy.getDefaultMaxAgeSeconds() == null || policy.getDefaultMaxAgeSeconds() > 0,
                "默认最大认证时长必须大于0");
        validateAcrValues(policy.getDefaultAcrValues());
        Set<String> mappedAcrUrns = validateAcrLoaMap(policy.getAcrLoaMap());
        validateMinimumAcrValue(policy.getMinimumAcrValue(), mappedAcrUrns);
        if ("pairwise".equalsIgnoreCase(StringUtils.trim(policy.getSubjectType()))) {
            ArgumentAssert.notBlank(policy.getSectorIdentifierUri(), "pairwise主体类型必须配置sector identifier URI");
        }
        if (OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT.equalsIgnoreCase(
                StringUtils.trim(policy.getTokenEndpointAuthMethod()))) {
            ArgumentAssert.isTrue(StringUtils.isNotBlank(policy.getJwks()) || StringUtils.isNotBlank(policy.getJwksUri()),
                    "private_key_jwt 必须配置公开 JWKS（jwks 或 jwks_uri）");
        }
    }

    private void validateAlgorithm(String value, String fieldName) {
        ArgumentAssert.isTrue(ApolloClientSpecification.isSupportedJwsAlgorithm(value),
                fieldName + "不受支持");
    }

    private void validateEnum(String value, Set<String> supportedValues, String fieldName) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        ArgumentAssert.isTrue(supportedValues.contains(value) || supportedValues.contains(StringUtils.upperCase(value))
                        || supportedValues.contains(StringUtils.lowerCase(value)),
                fieldName + "不受支持");
    }

    private void validateHttpsUri(String value, String fieldName) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        URI uri = URI.create(value.trim());
        ArgumentAssert.isTrue("https".equalsIgnoreCase(uri.getScheme()) && StringUtils.isNotBlank(uri.getHost())
                        && uri.getUserInfo() == null && uri.getFragment() == null
                        && (uri.getPort() == -1 || uri.getPort() == 443),
                fieldName + "必须是受控HTTPS地址");
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        ArgumentAssert.isTrue(!"localhost".equals(host) && !host.endsWith(".localhost")
                && !host.contains(":"), fieldName + "不允许本地地址或IPv6字面量");
        // DNS 解析预检查：每个解析地址都必须是可路由的公网地址。原字符串级 IP 扫描已替换，因为 internal.example.com 这类主机名可能解析到保留地址。
        ArgumentAssert.isTrue(ReservedNetworkAddressGuard.resolvesToPublicOnly(host),
                fieldName + "主机无法解析或解析到内网/保留地址");
    }

    private void validatePublicJwks(String jwks) {
        if (StringUtils.isBlank(jwks)) {
            return;
        }
        ArgumentAssert.isTrue(jwks.length() <= 65536, "JWKS超过最大长度");
        try {
            JsonNode root = objectMapper.readTree(jwks);
            JsonNode keys = root == null ? null : root.get("keys");
            ArgumentAssert.isTrue(root != null && root.isObject() && keys != null && keys.isArray() && keys.size() > 0,
                    "JWKS必须是非空密钥集合");
            for (JsonNode key : keys) {
                ArgumentAssert.isTrue(key.isObject() && StringUtils.isNotBlank(key.path("kty").asText()),
                        "JWKS包含无效密钥");
                for (String privateParameter : PRIVATE_JWK_PARAMETERS) {
                    ArgumentAssert.isTrue(!key.has(privateParameter), "JWKS不得包含私钥参数");
                }
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("JWKS不是有效JSON", exception);
        }
    }

    private void validateAcrValues(String acrValues) {
        if (StringUtils.isBlank(acrValues)) {
            return;
        }
        for (String acrValue : acrValues.trim().split("[\\s,]+")) {
            ArgumentAssert.isTrue(acrValue.matches("[A-Za-z0-9:._-]{1,128}"), "默认ACR值格式不合法");
        }
    }

    /**
     * 校验客户端最低 ACR：必须是本框架已登记的等级 URN。
     *
     * <p>不兼容旧 ACR/LoA：历史别名（例如 {@code urn:spark-iam:acr:pwd-otp}）不得作为最低等级，
     * 否则协议侧会把它当作"无法证明"而永久拒绝请求。</p>
     */
    private void validateMinimumAcrValue(String minimumAcrValue, Set<String> mappedAcrUrns) {
        if (StringUtils.isBlank(minimumAcrValue)) {
            return;
        }
        String value = minimumAcrValue.trim();
        ArgumentAssert.isTrue(
                com.github.sparkzxl.iam.server.assurance.AcrLevel.fromUrn(value) != null
                        || mappedAcrUrns.contains(value),
                "客户端最低ACR必须是已登记的等级，或在 acr_loa_map 中登记的自定义 URN");
    }

    /**
     * 校验客户端自定义 ACR → LoA 映射。
     *
     * <p>映射只允许 JSON 对象；键必须是合法 URN 形状，值是 0-100 的 LoA 秩。
     * 未登记的自定义 URN 在协议侧按"无法证明"处理，因此这里不要求 URN 属于内置等级。</p>
     *
     * @param acrLoaMap JSON 映射字符串；为空表示只用内置等级
     * @return 映射中登记的 URN 集合
     */
    private Set<String> validateAcrLoaMap(String acrLoaMap) {
        if (StringUtils.isBlank(acrLoaMap)) {
            return Collections.emptySet();
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(acrLoaMap);
        } catch (IOException exception) {
            throw new IllegalArgumentException("acr_loa_map 不是有效JSON", exception);
        }
        ArgumentAssert.isTrue(root != null && root.isObject() && root.size() > 0 && root.size() <= 64,
                "acr_loa_map 必须是非空 JSON 对象且不超过64项");
        Set<String> urns = new HashSet<>();
        java.util.Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            String urn = entry.getKey();
            ArgumentAssert.isTrue(urn != null && urn.matches("[A-Za-z0-9:._-]{1,128}"),
                    "acr_loa_map 的ACR键格式不合法");
            JsonNode rank = entry.getValue();
            ArgumentAssert.isTrue(rank != null && rank.isInt() && rank.asInt() >= 0 && rank.asInt() <= 100,
                    "acr_loa_map 的LoA秩必须是0-100的整数");
            urns.add(urn);
        }
        return urns;
    }
}
