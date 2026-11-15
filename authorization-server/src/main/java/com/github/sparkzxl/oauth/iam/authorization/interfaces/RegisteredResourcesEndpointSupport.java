package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.auth.ClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.DelegatingClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.spring.web.ServletIamWebRequestAdapter;
import com.github.sparkzxl.iam.spring.web.server.client.ClientAuthenticationPolicy;
import com.github.sparkzxl.iam.spring.web.server.client.ClientAuthenticationRequestConverter;
import com.github.sparkzxl.iam.spring.web.server.client.ClientAuthenticationTransport;
import com.github.sparkzxl.iam.spring.web.server.token.TokenEndpointRenderer;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * <p>
 * 资源契约端点的客户端认证与协议错误渲染支持（对齐框架 token 端点语义）。
 * </p>
 *
 * <p>认证复用宿主装配的 {@link ClientAuthenticationProvider} 链（含租户策略、失败计数与审计装饰），
 * 传输方式按 D1 固定为 {@code client_secret_basic/post}——契约端点不允许公开客户端与
 * access token（required-resource 策略下构成鸡生蛋）。协议错误统一经
 * {@link TokenEndpointRenderer} 输出，与 {@code /oauth/token} 同级渲染。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
final class RegisteredResourcesEndpointSupport {

    private final ClientAuthenticationRequestConverter clientAuthenticationConverter;
    private final ClientAuthenticationPolicy clientAuthenticationPolicy;
    private final TokenEndpointRenderer tokenRenderer;

    /**
     * 创建端点支持。
     *
     * @param clientAuthenticationProvider 宿主客户端认证链（delegating，含策略与审计装饰）
     * @param eventPublisher               授权服务器事件发布器
     * @param tokenRenderer                token 协议渲染器
     */
    RegisteredResourcesEndpointSupport(DelegatingClientAuthenticationProvider clientAuthenticationProvider,
                                       AuthorizationServerEventPublisher eventPublisher,
                                       TokenEndpointRenderer tokenRenderer) {
        if (clientAuthenticationProvider == null || tokenRenderer == null) {
            throw new IllegalArgumentException("Registered resources endpoint dependencies must not be null");
        }
        this.clientAuthenticationConverter = new ClientAuthenticationRequestConverter(
                new LinkedHashSet<>(Arrays.asList(
                        ClientAuthenticationTransport.CLIENT_SECRET_BASIC,
                        ClientAuthenticationTransport.CLIENT_SECRET_POST)));
        this.clientAuthenticationPolicy = new ClientAuthenticationPolicy(clientAuthenticationProvider,
                eventPublisher);
        this.tokenRenderer = tokenRenderer;
    }

    /**
     * 认证客户端（client_secret_basic/post）。
     *
     * @param request Servlet 请求
     * @return 已认证客户端
     * @throws IamException                    请求认证参数无效时抛出
     * @throws AuthorizationServerException    客户端认证失败时抛出
     */
    RegisteredClient authenticateClient(HttpServletRequest request) {
        return clientAuthenticationPolicy.authenticate(ServletIamWebRequestAdapter.adapt(request),
                clientAuthenticationConverter.delegate());
    }

    /**
     * 按协议失败渲染链输出错误响应。
     *
     * @param request   Servlet 请求
     * @param exception 授权服务器协议异常
     * @return 协议错误响应
     */
    ResponseEntity<Map<String, Object>> error(HttpServletRequest request,
                                              AuthorizationServerException exception) {
        // 原始失败随错误响应透传给渲染器：5xx 出口日志携带堆栈，客户端认证类 4xx 记单行。
        return error(request, exception.code(),
                exception.isDescriptionPublic() ? exception.getMessage() : null, exception);
    }

    /**
     * 按协议失败渲染链输出错误响应。
     *
     * @param request     Servlet 请求
     * @param errorCode   协议错误码
     * @param description 协议层显式给出的安全描述
     * @return 协议错误响应
     */
    ResponseEntity<Map<String, Object>> error(HttpServletRequest request, String errorCode,
                                              String description) {
        return toResponseEntity(tokenRenderer.error(
                ServletIamWebRequestAdapter.adapt(request), errorCode, description, null));
    }

    /**
     * 按协议失败渲染链输出错误响应。
     *
     * @param request     Servlet 请求
     * @param errorCode   协议错误码
     * @param description 协议层显式给出的安全描述
     * @param failure     原始失败
     * @return 协议错误响应
     */
    ResponseEntity<Map<String, Object>> error(HttpServletRequest request, String errorCode,
                                              String description, Throwable failure) {
        return toResponseEntity(tokenRenderer.error(
                ServletIamWebRequestAdapter.adapt(request), errorCode, description, failure));
    }

    /**
     * 协议响应公共头（与 token 端点一致：no-store / no-cache）。
     *
     * @return 响应头
     */
    HttpHeaders protocolHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setCacheControl("no-store");
        headers.setPragma("no-cache");
        return headers;
    }

    private ResponseEntity<Map<String, Object>> toResponseEntity(IamResponse protocolResponse) {
        HttpHeaders headers = protocolHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        for (String headerName : protocolResponse.headerValues().keySet()) {
            for (String headerValue : protocolResponse.headerValues().get(headerName)) {
                headers.set(headerName, headerValue);
            }
        }
        return new ResponseEntity<>(castBody(protocolResponse), headers,
                HttpStatus.valueOf(protocolResponse.status()));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castBody(IamResponse response) {
        return response.body() instanceof Map ? (Map<String, Object>) response.body() : null;
    }
}
