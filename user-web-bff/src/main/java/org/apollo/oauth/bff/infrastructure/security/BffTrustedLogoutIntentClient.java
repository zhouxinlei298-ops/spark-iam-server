package org.apollo.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistration;
import com.github.sparkzxl.iam.oidc.client.flow.OidcClientRegistrationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * BFF 侧可信退出意图签发客户端。
 *
 * <p>携带服务凭据与当前浏览器 SSO Cookie 调 AS 内部端点；签发失败一律返回空，
 * 由调用方退回普通确认流程，不影响本地退出。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
@Service
public class BffTrustedLogoutIntentClient {

    private static final Logger log = LoggerFactory.getLogger(BffTrustedLogoutIntentClient.class);
    private static final String SSO_COOKIE = "SPARK_IAM_SSO_LOCAL";
    private static final String INTERNAL_PATH = "/internal/logout-intents";

    private final BffProperties properties;
    private final OidcClientRegistrationRepository registrations;
    private final RestTemplate restTemplate;

    /**
     * 创建客户端。
     *
     * @param properties BFF 配置
     * @param registrations OIDC 注册
     */
    @org.springframework.beans.factory.annotation.Autowired
    public BffTrustedLogoutIntentClient(BffProperties properties,
                                        OidcClientRegistrationRepository registrations) {
        this(properties, registrations, defaultRestTemplate());
    }

    /**
     * 使用指定 RestTemplate 创建（测试可见）。
     *
     * @param properties BFF 配置
     * @param registrations OIDC 注册
     * @param restTemplate HTTP 客户端
     */
    BffTrustedLogoutIntentClient(BffProperties properties,
                                 OidcClientRegistrationRepository registrations,
                                 RestTemplate restTemplate) {
        this.properties = properties;
        this.registrations = registrations;
        this.restTemplate = restTemplate;
    }

    private static RestTemplate defaultRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(1000);
        return new RestTemplate(factory);
    }

    /**
     * 尝试签发退出意图。
     *
     * @param request 当前浏览器请求
     * @param registrationId 注册标识
     * @param requestState 原始 state
     * @param endSessionUri end-session URI（不含 intent）
     * @return 意图引用；未配置、无 SSO Cookie 或调用失败时为空
     */
    public Optional<String> issue(HttpServletRequest request, String registrationId,
                                  String requestState, URI endSessionUri) {
        String token = properties.getLogoutIntentServiceToken();
        if (token == null || token.trim().length() < 32) {
            return Optional.empty();
        }
        String ssoCookie = ssoCookie(request);
        if (ssoCookie == null) {
            return Optional.empty();
        }
        Optional<OidcClientRegistration> registration = registrations
                .findByRegistrationId(registrationId);
        if (!registration.isPresent() || registration.get().oauth2().issuer() == null) {
            return Optional.empty();
        }
        URI endpoint = URI.create(registration.get().oauth2().issuer().toString() + INTERNAL_PATH);
        String postLogoutRedirectUri = org.springframework.web.util.UriComponentsBuilder
                .fromUri(endSessionUri).build().getQueryParams()
                .getFirst("post_logout_redirect_uri");
        if (postLogoutRedirectUri == null || postLogoutRedirectUri.trim().isEmpty()) {
            return Optional.empty();
        }
        Map<String, String> body = new LinkedHashMap<>();
        body.put("clientId", registration.get().oauth2().clientId());
        body.put("requestState", requestState);
        body.put("postLogoutRedirectUri", postLogoutRedirectUri);
        body.put("originalRequestUri", endSessionUri.toString());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        headers.set(HttpHeaders.COOKIE, SSO_COOKIE + "=" + ssoCookie);
        try {
            ResponseEntity<Map> response = restTemplate.exchange(endpoint, HttpMethod.POST,
                    new HttpEntity<>(body, headers), Map.class);
            if (response.getStatusCodeValue() == 200 && response.getBody() != null) {
                Object intentId = response.getBody().get("intentId");
                return intentId == null ? Optional.empty() : Optional.of(intentId.toString());
            }
        } catch (RuntimeException failure) {
            log.warn("trusted logout intent issuance failed; falling back to confirmation | errorType={}",
                    failure.getClass().getSimpleName());
        }
        return Optional.empty();
    }

    private static String ssoCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (SSO_COOKIE.equals(cookie.getName()) && cookie.getValue() != null
                    && !cookie.getValue().trim().isEmpty()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
