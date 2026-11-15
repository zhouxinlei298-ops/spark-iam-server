package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.client.auth.DelegatingClientAuthenticationProvider;
import com.github.sparkzxl.iam.oauth2.client.contract.ResourceContractClient;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.spring.web.server.token.TokenEndpointRenderer;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.iam.authorization.application.service.RegisteredResourceContractService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 客户端资源契约端点（RFC 7592 风格客户端凭证直连，049 号计划增量 1）。
 * </p>
 *
 * <p>消费方以 {@code client_secret_basic/post} 认证后读取自身契约
 * （{@code client_id / audience_policy / resources / contract_version}），用于替代
 * 「服务端配一份、消费方代码人肉记一份」的双向人工同步。只读幂等：
 * {@code contract_version} 兼作 ETag，携带匹配的 {@code If-None-Match} 时返回 304。
 * 认证失败按 {@code /oauth/token} 同级协议错误渲染；应用未登记、停用或配置非法时
 * fail-closed 拒绝，不做部分下发。限流与审计由宿主客户端认证链
 * （{@code PolicyEnforcingClientAuthenticationProvider} 装饰器）继承 token 端点同级配置。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
@RestController
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RegisteredResourceContractController {

    private final RegisteredResourceContractService contractService;
    private final RegisteredResourcesEndpointSupport endpointSupport;

    /**
     * 创建契约端点控制器。
     *
     * @param contractService              契约分发服务
     * @param clientAuthenticationProvider 宿主客户端认证链（与 introspection / revocation 同一 delegating 实例）
     * @param eventPublisher               授权服务器事件发布器
     * @param tokenRenderer                token 协议渲染器
     */
    public RegisteredResourceContractController(RegisteredResourceContractService contractService,
                                                DelegatingClientAuthenticationProvider clientAuthenticationProvider,
                                                AuthorizationServerEventPublisher eventPublisher,
                                                TokenEndpointRenderer tokenRenderer) {
        this.contractService = contractService;
        this.endpointSupport = new RegisteredResourcesEndpointSupport(clientAuthenticationProvider,
                eventPublisher, tokenRenderer);
    }

    /**
     * 读取当前客户端的资源契约；GET（client_secret_basic）与 POST（client_secret_post 表单）
     * 均可，受部署基线 client-authentication-methods 约束，与 {@code /oauth/token} 同级。
     *
     * @param request Servlet 请求（携带客户端凭证）
     * @return 契约响应；304 表示契约未变化
     */
    @RequestMapping(value = "/oauth/registered-resources",
            method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<Map<String, Object>> registeredResources(HttpServletRequest request) {
        try {
            RegisteredClient client = endpointSupport.authenticateClient(request);
            Map<String, Object> contract = contractService.contract(client.clientId());
            if (contract == null) {
                // fail-closed：未登记/停用/非法配置一律不部分下发；not_found 经 token 契约渲染链
                // 收敛为 invalid_request + business_error_code，与 /oauth/token 同级语义。
                return endpointSupport.error(request, OAuth2ErrorCodes.NOT_FOUND, null);
            }
            String contractVersion = String.valueOf(contract.get("contract_version"));
            HttpHeaders headers = endpointSupport.protocolHeaders();
            headers.setETag(quotedVersion(contractVersion));
            if (matchesIfNoneMatch(request, contractVersion)) {
                return new ResponseEntity<>(headers, HttpStatus.NOT_MODIFIED);
            }
            headers.setContentType(MediaType.APPLICATION_JSON);
            return new ResponseEntity<>(contract, headers, HttpStatus.OK);
        } catch (AuthorizationServerException exception) {
            return endpointSupport.error(request, exception);
        } catch (IamException exception) {
            // 原始失败随错误响应透传给渲染器出口日志：5xx 携带堆栈，4xx 记单行。
            return endpointSupport.error(request, exception.code(), null, exception);
        }
    }

    private static String quotedVersion(String contractVersion) {
        return "\"" + contractVersion + "\"";
    }

    private static boolean matchesIfNoneMatch(HttpServletRequest request, String contractVersion) {
        String ifNoneMatch = request.getHeader(HttpHeaders.IF_NONE_MATCH);
        return ifNoneMatch != null && ifNoneMatch.contains(contractVersion);
    }
}
