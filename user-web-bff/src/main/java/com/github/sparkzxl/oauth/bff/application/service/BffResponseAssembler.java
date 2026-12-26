package com.github.sparkzxl.oauth.bff.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.base.result.R;
import com.github.sparkzxl.iam.bff.BffReturnPathSanitizer;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.bff.infrastructure.api.BffAdminApiClient;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.springframework.http.*;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * BFF响应Assembler。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
public final class BffResponseAssembler {

    private static final String DEFAULT_RETURN_TO = "/";

    private final BffProperties properties;
    private final BffAdminApiClient adminApiClient;
    private final ObjectMapper objectMapper;
    private final DeploymentContract deploymentContract;

    /**
     * BffResponseAssembler构造器。
     *
     * @param properties         properties参数
     * @param adminApiClient 管理Api客户端参数
     * @param objectMapper       objectMapper参数
     * @param deploymentContract 部署契约参数
     */
    public BffResponseAssembler(BffProperties properties, BffAdminApiClient adminApiClient,
                                ObjectMapper objectMapper, DeploymentContract deploymentContract) {
        this.properties = properties;
        this.adminApiClient = adminApiClient;
        this.objectMapper = objectMapper;
        this.deploymentContract = requireContract(deploymentContract);
    }

    /**
     * 会话Body。
     *
     * @param identity        身份参数
     * @param session         会话参数
     * @param canSwitchTenant can切换租户参数
     * @return 键值对结果
     */
    public Map<String, Object> sessionBody(AuthenticatedIdentity identity, BffSession session,
                                           boolean canSwitchTenant) {
        Map<String, Object> body = new LinkedHashMap<>(identity.claims());
        body.put("csrf_token", session.csrfToken());
        body.put("sub", identity.principal().subject());
        body.put("preferred_username", identity.principal().username());
        putIfNotBlank(body, "name", stringClaim(identity.claims(), "name"));
        body.put("email", identity.principal().email());
        body.put("can_switch_tenant", canSwitchTenant);
        enrichWithPersonalInfo(body, session);
        body.put("preferred_username", preferredUsername(body));
        // BFF 会话只暴露 OIDC 标准字段 preferred_username，避免与业务字段 username 重复。
        body.remove("username");
        return body;
    }

    /**
     * 解析下发给浏览器的登录账号。
     *
     * <p>优先取认证主体上的用户名；它来自回调声明里的 {@code preferred_username}，声明映射未配置该项时为空。
     * 此时回退到个人资料里的登录账号（{@code username}），由调用方随后移除该业务字段。</p>
     *
     * @param body 已合并个人资料的会话体
     * @return 登录账号；两处都没有时为 {@code null}
     */
    private String preferredUsername(Map<String, Object> body) {
        Object fromIdentity = body.get("preferred_username");
        if (fromIdentity instanceof String && StringUtils.isNotBlank((String) fromIdentity)) {
            return (String) fromIdentity;
        }
        Object fromProfile = body.get("username");
        return fromProfile instanceof String && StringUtils.isNotBlank((String) fromProfile)
                ? (String) fromProfile : null;
    }

    private String stringClaim(Map<String, Object> claims, String name) {
        Object value = claims == null ? null : claims.get(name);
        return value instanceof String ? (String) value : null;
    }

    private void putIfNotBlank(Map<String, Object> target, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            target.put(key, value);
        }
    }

    /**
     * 重定向失败。
     *
     * @param failure 失败参数
     * @return 处理结果
     */
    public ResponseEntity<Void> redirectFailure(BffCallbackFailure failure) {
        BffCallbackFailure resolved = failure == null
                ? BffCallbackFailure.AUTHENTICATION_FAILED : failure;
        UriComponentsBuilder location = UriComponentsBuilder.fromPath("/403")
                .queryParam("auth_error", resolved.publicError());
        String correlationId = StringUtils.trimToNull(CorrelationContext.current());
        if (correlationId != null) {
            location.queryParam("reference", correlationId);
        }
        return redirect(frontendLocation(location.build().encode().toUriString()));
    }

    /**
     * 重定向。
     *
     * @param location 位置参数
     * @return 处理结果
     */
    public ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).header(HttpHeaders.LOCATION, location)
                .header(com.google.common.net.HttpHeaders.REFERRER_POLICY, "no-referrer")
                .cacheControl(CacheControl.noStore()).build();
    }

    /**
     * frontend位置。
     *
     * @param returnTo returnTo参数
     * @return 字符串结果
     */
    public String frontendLocation(String returnTo) {
        return deploymentContract.browserOrigin().resolve(normalizeReturnTo(returnTo)).toASCIIString();
    }

    /**
     * 规范化返回目标。
     *
     * @param returnTo 返回目标参数
     * @return 字符串结果
     */
    public String normalizeReturnTo(String returnTo) {
        if (StringUtils.isBlank(returnTo)) {
            return DEFAULT_RETURN_TO;
        }
        try {
            String sanitized = BffReturnPathSanitizer.sanitize(returnTo,
                    deploymentContract.browserOrigin().toString());
            URI uri = URI.create(sanitized);
            String path = uri.getRawPath();
            if (uri.isAbsolute() || uri.getRawAuthority() != null || StringUtils.isBlank(path)
                    || !path.startsWith("/") || path.startsWith("//")
                    || path.startsWith("/oauth/") || path.startsWith("/api/")
                    || path.startsWith("/bff/")) {
                return DEFAULT_RETURN_TO;
            }
            return uri.toASCIIString();
        } catch (RuntimeException exception) {
            return DEFAULT_RETURN_TO;
        }
    }

    /**
     * normalize租户ID。
     *
     * @param tenantId 租户ID
     * @return 字符串结果
     */
    public static String normalizeTenantId(String tenantId) {
        String normalized = StringUtils.trimToNull(tenantId);
        if (normalized == null || normalized.length() > 128
                || normalized.indexOf('\r') >= 0 || normalized.indexOf('\n') >= 0) {
            return null;
        }
        return normalized;
    }

    /**
     * 未授权。
     *
     * @return 处理结果
     */
    public static ResponseEntity<Void> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore()).build();
    }

    /**
     * bad请求。
     *
     * @return 处理结果
     */
    public static ResponseEntity<?> badRequest() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).build();
    }

    private void enrichWithPersonalInfo(Map<String, Object> body, BffSession session) {
        if (adminApiClient == null) {
            return;
        }
        // 类路径存在 jackson-dataformat-cbor 时 Spring 会同时注册 CBOR 转换器；出站客户端以 byte[] 作为响应类型
        // 推导 Accept 会得到 application/octet-stream, application/cbor, ... 的顺序，下游内容协商会直接返回
        // application/cbor。个人资料固定是 JSON 接口，这里显式声明 Accept，避免被 CBOR 抢走。
        HttpHeaders requestHeaders = new HttpHeaders();
        requestHeaders.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        ResponseEntity<?> response = adminApiClient.forward(HttpMethod.GET, "/me/info", null,
                requestHeaders, new byte[0], session);
        HttpStatus downstreamStatus = response.getStatusCode();
        if (!downstreamStatus.is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("Unable to load personal identity information: downstreamStatus="
                    + downstreamStatus);
        }
        R<Map<String, Object>> personalInfo = parsePersonalInfo(response.getBody());
        // sparkzxl 约定用 HTTP 200 + body 表达业务失败：这里不做区分，任何失败都不组装会话体，
        // 由会话层统一按 401 终止（前端一律走重新认证）。
        if (!personalInfo.isSuccess()) {
            throw new IllegalStateException("Unable to load personal identity information: code="
                    + personalInfo.getCode() + " errorMessage=" + personalInfo.getErrorMessage());
        }
        if (personalInfo.getResult() != null) {
            body.putAll(personalInfo.getResult());
        }
    }

    /**
     * 解析个人资料接口的应答信封。
     *
     * @param responseBody 管理面出站客户端返回的响应体
     * @return 应答信封
     * @throws IllegalStateException 响应体不是可识别的应答信封时抛出，调用方按 fail-closed 处理
     */
    private R<Map<String, Object>> parsePersonalInfo(Object responseBody) {
        try {
            return objectMapper.convertValue(responseBody, new TypeReference<R<Map<String, Object>>>() {
            });
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to parse personal identity information", exception);
        }
    }

    private DeploymentContract requireContract(DeploymentContract value) {
        if (value == null) {
            throw new IllegalStateException("deployment contract is required");
        }
        return value;
    }
}
