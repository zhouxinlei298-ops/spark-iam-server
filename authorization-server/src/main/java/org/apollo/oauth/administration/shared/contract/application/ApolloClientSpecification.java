package org.apollo.oauth.administration.shared.contract.application;

import com.github.sparkzxl.iam.core.oauth2.*;
import com.github.sparkzxl.iam.oidc.client.idtoken.OidcJwsAlgorithm;

import java.net.URI;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.*;

import org.apache.commons.lang3.StringUtils;

/**
 * Apollo客户端Specification。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public final class ApolloClientSpecification {

    private static final Set<String> APPROVED_SERVER_GRANTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            OAuth2Grant.AUTHORIZATION_CODE.value(),
            OAuth2Grant.REFRESH_TOKEN.value(),
            OAuth2Grant.CLIENT_CREDENTIALS.value(),
            ExtensionOAuth2Grant.EXTENSION_PASSWORD.value(),
            ExtensionOAuth2Grant.EXTENSION_CA.value(),
            ExtensionOAuth2Grant.EXTENSION_SOCIAL_LOGIN_TICKET.value())));
    private static final Set<String> REFRESHABLE_EXTENSION_GRANTS = Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
            ExtensionOAuth2Grant.EXTENSION_PASSWORD.value(),
            ExtensionOAuth2Grant.EXTENSION_CA.value(),
            ExtensionOAuth2Grant.EXTENSION_SOCIAL_LOGIN_TICKET.value())));
    private static final Set<String> APPROVED_JWS_ALGORITHMS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    OidcJwsAlgorithm.RS256.value(),
                    OidcJwsAlgorithm.ES256.value())));
    private static final Set<String> SUBJECT_TYPES = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList("public", "pairwise")));
    private static final Set<String> AUTHENTICATION_METHODS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(OAuth2ClientAuthenticationMethods.CLIENT_SECRET_POST,
                    OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT)));
    private final java.util.List<URI> allowedHttpRedirectOrigins;

    /**
     * Apollo客户端Specification构造器。
     */
    public ApolloClientSpecification() {
        this(java.util.Collections.<URI>emptyList());
    }

    /**
     * Apollo客户端Specification构造器。
     *
     * @param allowedHttpRedirectOrigin K8s 等内网部署的受控 HTTP 回调 origin，须与部署 browser-origin 一致；
     *                                  仅接受 http scheme，https 部署无需该放行应传 {@code null}
     */
    public ApolloClientSpecification(URI allowedHttpRedirectOrigin) {
        this(allowedHttpRedirectOrigin == null
                ? java.util.Collections.<URI>emptyList()
                : java.util.Collections.singletonList(allowedHttpRedirectOrigin));
    }

    /**
     * 多 origin 构造：允许部署额外声明第三方应用的受控 HTTP 回调 origin。
     *
     * @param allowedHttpRedirectOrigins 受控 HTTP 回调 origin 列表（可含部署 browser-origin）
     */
    public ApolloClientSpecification(java.util.List<URI> allowedHttpRedirectOrigins) {
        java.util.List<URI> checked = new java.util.ArrayList<>();
        if (allowedHttpRedirectOrigins != null) {
            for (URI origin : allowedHttpRedirectOrigins) {
                if (origin == null) {
                    continue;
                }
                if (!"http".equalsIgnoreCase(origin.getScheme())
                        || StringUtils.isBlank(origin.getHost())
                        || origin.getUserInfo() != null
                        || StringUtils.isNotEmpty(origin.getPath())
                        || origin.getQuery() != null
                        || origin.getFragment() != null) {
                    throw new IllegalArgumentException("allowed HTTP redirect URI origin is invalid");
                }
                checked.add(origin);
            }
        }
        this.allowedHttpRedirectOrigins = java.util.Collections.unmodifiableList(checked);
    }

    /**
     * rejection原因。
     *
     * @param client 客户端参数
     * @return 查询结果，可能为空
     */
    public Optional<String> rejectionReason(RegisteredClientSnapshot client) {
        if (client == null || client.getApplicationId() == null || client.getTenantId() == null) {
            return Optional.of("application snapshot is incomplete");
        }
        String applicationType = applicationType(client);
        if (!isPublicApplication(applicationType) && !AppTypeEnum.SERVER.getCode().equals(applicationType)) {
            return Optional.of("application type is not supported");
        }
        Optional<String> structuralFailure = structuralFailure(client);
        if (structuralFailure.isPresent()) {
            return structuralFailure;
        }
        if (isPublicApplication(applicationType)) {
            return publicClientFailure(client);
        }
        return serverClientFailure(client);
    }

    /**
     * 判断公开应用。
     *
     * @param client 客户端参数
     * @return 是否成功
     */
    public boolean isPublicApplication(RegisteredClientSnapshot client) {
        return isPublicApplication(applicationType(client));
    }

    /**
     * 授权许可。
     *
     * @param client 客户端参数
     * @return 结果列表，无匹配记录时为空
     */
    public Set<String> grants(RegisteredClientSnapshot client) {
        Set<String> grants = new LinkedHashSet<>();
        for (String value : client.getGrantTypes()) {
            grants.add(normalize(value));
        }
        if (!Collections.disjoint(grants, REFRESHABLE_EXTENSION_GRANTS)) {
            grants.add(OAuth2Grant.REFRESH_TOKEN.value());
        }
        return Collections.unmodifiableSet(grants);
    }

    /**
     * 应用类型。
     *
     * @param client 客户端参数
     * @return 字符串结果
     */
    public String applicationType(RegisteredClientSnapshot client) {
        return normalize(client.getApplicationType());
    }

    /**
     * 客户端认证Method。
     *
     * @param client 客户端参数
     * @return 字符串结果
     */
    public String clientAuthenticationMethod(RegisteredClientSnapshot client) {
        String configured = normalize(client.getTokenEndpointAuthenticationMethod());
        if (OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT.equals(configured)) {
            return OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT;
        }
        return OAuth2ClientAuthenticationMethods.CLIENT_SECRET_POST;
    }

    private Optional<String> structuralFailure(RegisteredClientSnapshot client) {
        if (client.getGrantTypes().isEmpty()) {
            return Optional.of("client must declare at least one grant");
        }
        for (String grant : client.getGrantTypes()) {
            if (StringUtils.isBlank(grant) || !APPROVED_SERVER_GRANTS.contains(normalize(grant))) {
                return Optional.of("grant is not approved for SparkIAM");
            }
        }
        Set<String> grants = grants(client);
        boolean authorizationCode = grants.contains(OAuth2Grant.AUTHORIZATION_CODE.value());
        // redirect_uri 的 scheme/host 校验只对含授权码的客户端执行：其余客户端的回调字段无作用，
        // 历史 http 集群域名不应因此整条拒绝。必填规则保持原样（public/含授权码的 server client）。
        if (authorizationCode && !client.getRedirectUris().isEmpty() && !client.getRedirectUris().stream()
                .allMatch(this::isAllowedRedirectUri)) {
            return Optional.of("redirect URI must be an absolute URI without a fragment");
        }
        if (authorizationCode && !client.getPostLogoutRedirectUris().stream().allMatch(this::isAllowedRedirectUri)) {
            return Optional.of("post logout redirect URI must be an absolute URI without a fragment");
        }
        if (!isSupportedJwsAlgorithm(client.getIdTokenSignedResponseAlgorithm())
                || !isSupportedJwsAlgorithm(client.getTokenEndpointAuthenticationSigningAlgorithm())) {
            return Optional.of("client algorithm is not supported");
        }
        if (StringUtils.isNotBlank(client.getSubjectType())
                && !SUBJECT_TYPES.contains(normalize(client.getSubjectType()))) {
            return Optional.of("subject type is not supported");
        }
        if (StringUtils.isNotBlank(client.getTokenEndpointAuthenticationMethod())
                && !AUTHENTICATION_METHODS.contains(normalize(client.getTokenEndpointAuthenticationMethod()))) {
            return Optional.of("client authentication method is not supported");
        }
        if (!isPositiveOrNull(client.getAuthorizationCodeTtlSeconds())
                || !isPositiveOrNull(client.getAccessTokenTtlSeconds())
                || !isPositiveOrNull(client.getRefreshTokenTtlSeconds())
                || !isPositiveOrNull(client.getIdTokenTtlSeconds())
                || !isPositiveOrNull(client.getDefaultMaxAgeSeconds())) {
            return Optional.of("client duration overrides must be positive");
        }
        if ("pairwise".equals(normalize(client.getSubjectType()))
                && StringUtils.isBlank(client.getSectorIdentifierUri())) {
            return Optional.of("pairwise subject requires sector_identifier_uri");
        }
        if (authorizationCode && !client.getRedirectUris().isEmpty()
                && !Collections.singleton(OAuth2ResponseTypes.CODE)
                .equals(normalizedResponseTypes(client))) {
            return Optional.of("authorization_code clients must register the code response type");
        }
        return Optional.empty();
    }

    private Optional<String> publicClientFailure(RegisteredClientSnapshot client) {
        if (client.isClientCredentialConfigured() || !client.getClientCredentialVerifiers().isEmpty()
                || client.isAutoApprove()
                || !client.isPkceRequired()
                || !OAuth2PkceMethods.S256.equalsIgnoreCase(normalize(client.getCodeChallengeMethod()))
                || !Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE.value()).equals(grants(client))
                || !Collections.singleton(OAuth2ResponseTypes.CODE)
                .equals(normalizedResponseTypes(client))
                || client.getRedirectUris().isEmpty()) {
            return client.isAutoApprove()
                    ? Optional.of("public client must not skip consent")
                    : Optional.of("public client must use authorization_code with PKCE S256 and without a secret");
        }
        return Optional.empty();
    }

    private Optional<String> serverClientFailure(RegisteredClientSnapshot client) {
        if (!client.isClientCredentialConfigured() || client.getClientCredentialVerifiers().isEmpty()) {
            return Optional.of("server client requires a configured credential");
        }
        if (client.isPkceRequired() && !OAuth2PkceMethods.S256.equalsIgnoreCase(
                normalize(client.getCodeChallengeMethod()))) {
            return Optional.of("server client PKCE must use S256 when enabled");
        }
        if (OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT.equals(clientAuthenticationMethod(client))
                && client.getJwks().isEmpty() && StringUtils.isBlank(client.getJwksUri())) {
            return Optional.of("private_key_jwt requires published public keys");
        }
        if (StringUtils.isNotBlank(client.getJwksUri()) && !isHttpsUri(client.getJwksUri())) {
            return Optional.of("private_key_jwt JWKS URI must use HTTPS");
        }
        if (grants(client).contains(OAuth2Grant.AUTHORIZATION_CODE.value())
                && client.getRedirectUris().isEmpty()) {
            return Optional.of("authorization_code clients must register a redirect URI");
        }
        return Optional.empty();
    }

    private Set<String> normalizedResponseTypes(RegisteredClientSnapshot client) {
        Set<String> values = new LinkedHashSet<>();
        for (String responseType : client.getResponseTypes()) {
            values.add(normalize(responseType));
        }
        return values;
    }

    /**
     * 校验显式填写的登录或退出回调，复用运行期 URI 准入规则。
     *
     * @param values 以空白或逗号分隔的精确 URI
     * @throws IllegalArgumentException 回调缺失或不符合准入规则时抛出
     */
    public void validateCallbackUris(String values) {
        if (StringUtils.isBlank(values)) {
            throw new IllegalArgumentException("回调地址不能为空");
        }
        for (String value : values.trim().split("[,\\s]+")) {
            if (!isAllowedRedirectUri(value)) {
                throw new IllegalArgumentException("回调地址必须符合客户端URI准入规则");
            }
        }
    }

    private boolean isAllowedRedirectUri(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null) {
                return false;
            }
            if ("https".equalsIgnoreCase(uri.getScheme())) {
                return true;
            }
            return "http".equalsIgnoreCase(uri.getScheme())
                    && (isNonPublicHttpHost(uri.getHost()) || isConfiguredHttpOrigin(uri));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private boolean isHttpsUri(String value) {
        try {
            URI uri = URI.create(value);
            return "https".equalsIgnoreCase(uri.getScheme()) && StringUtils.isNotBlank(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /**
     * 判断 HTTP 回调是否使用非公网地址。
     *
     * <p>为避免管理端登记时发生 DNS 依赖，只对 IP 字面量做网段判定；{@code localhost}
     * 作为本机约定继续放行。其他 HTTP 域名仍必须精确匹配部署 browser-origin。</p>
     *
     * @param host URI 解析后的 host
     * @return 非公网 IP、IPv4-mapped IPv6 或 localhost 时为 true
     */
    private static boolean isNonPublicHttpHost(String host) {
        String normalized = normalizeHost(host);
        return "localhost".equals(normalized)
                || (isIpLiteral(normalized) && isNonPublicInetAddress(normalized));
    }

    private static boolean isIpLiteral(String host) {
        return host.indexOf(':') >= 0 || isDecimalIPv4(host);
    }

    private static boolean isDecimalIPv4(String host) {
        String[] labels = host.split("\\.", -1);
        if (labels.length != 4) {
            return false;
        }
        for (String label : labels) {
            if (!label.matches("\\d{1,3}")) {
                return false;
            }
            if (Integer.parseInt(label) > 255) {
                return false;
            }
        }
        return true;
    }

    private static boolean isNonPublicInetAddress(String host) {
        try {
            InetAddress address = InetAddress.getByName(host);
            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()) {
                return true;
            }
            if (address instanceof Inet4Address) {
                return isNonPublicIPv4(address.getAddress());
            }
            if (address instanceof Inet6Address) {
                return isNonPublicIPv6(address.getAddress());
            }
            return false;
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean isNonPublicIPv4(byte[] address) {
        int first = address[0] & 0xff;
        int second = address[1] & 0xff;
        int third = address[2] & 0xff;

        if (first == 0 || first == 10 || first == 127) {
            return true;
        }
        // 100.64/10：Carrier-Grade NAT。
        if (first == 100 && second >= 64 && second <= 127) {
            return true;
        }
        if (first == 169 && second == 254) {
            return true;
        }
        if (first == 172 && second >= 16 && second <= 31) {
            return true;
        }
        if (first == 192 && second == 168) {
            return true;
        }
        // IETF 协议、文档与基准测试等特殊用途网段不属于公网单播。
        if (first == 192 && second == 0 && (third == 0 || third == 2)) {
            return true;
        }
        if (first == 198 && ((second == 18 || second == 19)
                || (second == 51 && third == 100))) {
            return true;
        }
        if (first == 203 && second == 0 && third == 113) {
            return true;
        }
        return first >= 224;
    }

    private static boolean isNonPublicIPv6(byte[] address) {
        int first = address[0] & 0xff;
        int second = address[1] & 0xff;

        // fc00::/7 唯一本地地址；fe80::/10 链路本地；ff00::/8 多播。
        if (first >= 0xfc && first <= 0xfd) {
            return true;
        }
        if (first == 0xfe && (second & 0xc0) == 0x80) {
            return true;
        }
        if (first == 0xff) {
            return true;
        }
        // 2001:db8::/32 文档专用。
        if (first == 0x20 && second == 0x01
                && (address[2] & 0xff) == 0x0d && (address[3] & 0xff) == 0xb8) {
            return true;
        }
        // ::ffff:0:0/96 使用内嵌 IPv4 的实际网段判定。
        if (isZeroRange(address, 0, 10)
                && address[10] == (byte) 0xff && address[11] == (byte) 0xff) {
            return isNonPublicIPv4(Arrays.copyOfRange(address, 12, 16));
        }
        // 64:ff9b:1::/48 本地-use NAT64 前缀。
        return first == 0x64 && second == 0xff
                && (address[2] & 0xff) == 0x9b && (address[3] & 0xff) == 0x01;
    }

    private static boolean isZeroRange(byte[] address, int from, int to) {
        for (int index = from; index < to; index++) {
            if (address[index] != 0) {
                return false;
            }
        }
        return true;
    }

    private boolean isConfiguredHttpOrigin(URI uri) {
        for (URI origin : allowedHttpRedirectOrigins) {
            if (uri.getScheme().equalsIgnoreCase(origin.getScheme())
                    && normalizeHost(uri.getHost()).equals(normalizeHost(origin.getHost()))
                    && uri.getPort() == origin.getPort()) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeHost(String host) {
        String normalized = StringUtils.trimToEmpty(host).toLowerCase(Locale.ROOT);
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            return normalized.substring(1, normalized.length() - 1);
        }
        return normalized;
    }

    /**
     * 判断SupportedJwsAlgorithm。
     *
     * @param value 值参数
     * @return 是否成功
     */
    public static boolean isSupportedJwsAlgorithm(String value) {
        return StringUtils.isBlank(value) || APPROVED_JWS_ALGORITHMS.contains(normalize(value).toUpperCase(Locale.ROOT));
    }

    private boolean isPositiveOrNull(Long value) {
        return value == null || value.longValue() > 0;
    }

    private boolean isPublicApplication(String applicationType) {
        return AppTypeEnum.PC.getCode().equals(applicationType)
                || AppTypeEnum.APP.getCode().equals(applicationType)
                || AppTypeEnum.WAP.getCode().equals(applicationType);
    }

    private static String normalize(String value) {
        return StringUtils.isBlank(value) ? null : value.trim().toLowerCase(Locale.ROOT);
    }
}
