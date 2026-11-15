package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.server.client.DefaultClientSecretVerifier;
import com.github.sparkzxl.iam.server.client.InMemoryRegisteredClientRepository;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.auth.ClientSecretPostAuthenticationProvider;
import com.github.sparkzxl.iam.server.client.auth.DelegatingClientAuthenticationProvider;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventPublisher;
import com.github.sparkzxl.iam.spring.web.server.AuthorizationServerWebCoreInfrastructureFactory;
import com.github.sparkzxl.iam.spring.web.server.token.TokenEndpointRenderer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractEntry;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot;
import com.github.sparkzxl.oauth.bootstrap.config.ApolloProtocolFailureRenderingConfiguration;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolPlaneAudiencePolicyReader;
import com.github.sparkzxl.oauth.iam.authorization.application.service.RegisteredResourceContractService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 客户端资源契约端点契约测试（049 号计划增量 1 三态）。
 *
 * <p>认证失败 401 invalid_client（Basic 挑战与 /oauth/token 同级）；正常 200 下发契约且
 * {@code contract_version} 兼作 ETag（If-None-Match 未变化返回 304）；fail-closed
 * （未登记/停用/非法配置）走既有协议失败渲染链，不部分下发。不启动 Spring 容器，
 * 直接装配真实框架端点件与宿主响应策略。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
class RegisteredResourceContractControllerTest {

    private static final String CLIENT_ID = "basic-contract-client";
    private static final String CLIENT_SECRET = "contract-secret";
    private static final String POST_CLIENT_ID = "post-contract-client";
    private static final String POST_CLIENT_SECRET = "post-contract-secret";
    private static final String RESOURCE = "https://api.example.com/orders";
    private static final String AUDIENCE = "https://orders.example.com";

    @Test
    void authenticatedClientReadsItsOwnContractWithEtag() {
        Fixture fixture = new Fixture(query -> Optional.of(new RegisteredResourceContractSnapshot(
                CLIENT_ID, "tenant-a", 3L, Collections.singletonList(
                new RegisteredResourceContractEntry(RESOURCE, AUDIENCE, "订单服务", 2L)))));

        ResponseEntity<Map<String, Object>> response = fixture.controller()
                .registeredResources(basicRequest(CLIENT_ID, CLIENT_SECRET, null));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> body = response.getBody();
        assertEquals(CLIENT_ID, body.get("client_id"));
        assertEquals("required-resource", body.get("audience_policy"));
        assertTrue(body.get("contract_version").toString().length() == 64);
        String etag = response.getHeaders().getFirst("ETag");
        assertEquals("\"" + body.get("contract_version") + "\"", etag, "contract_version 兼作 ETag");
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertTrue(String.valueOf(body).contains(RESOURCE));
        assertTrue(String.valueOf(body).contains("订单服务"));

        ResponseEntity<Map<String, Object>> notModified = fixture.controller()
                .registeredResources(basicRequest(CLIENT_ID, CLIENT_SECRET, etag));
        assertEquals(HttpStatus.NOT_MODIFIED, notModified.getStatusCode(), "契约未变化时刷新零成本");
        assertNull(notModified.getBody());
    }

    @Test
    void wrongSecretIsRejectedAsInvalidClientWithBasicChallenge() {
        Fixture fixture = new Fixture(query -> Optional.empty());

        ResponseEntity<Map<String, Object>> response = fixture.controller()
                .registeredResources(basicRequest(CLIENT_ID, "wrong-secret", null));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("invalid_client", response.getBody().get("error"));
        assertTrue(String.valueOf(response.getHeaders().getFirst("WWW-Authenticate")).startsWith("Basic"),
                "Basic 认证失败按 /oauth/token 同级渲染挑战");
    }

    @Test
    void failClosedConfigurationIsRenderedThroughTheProtocolFailureChain() {
        Fixture fixture = new Fixture(query -> Optional.empty());

        ResponseEntity<Map<String, Object>> response = fixture.controller()
                .registeredResources(basicRequest(CLIENT_ID, CLIENT_SECRET, null));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(),
                "not_found 不在 token 契约白名单，由既有渲染链收敛（保留业务码）");
        assertEquals("invalid_request", response.getBody().get("error"));
        assertEquals("not_found", response.getBody().get("iam_error_code"),
                "fail-closed 语义保留：业务码随响应保留，消费方可区分『配置缺失』与『传错参数』");
    }

    @Test
    void contractEndpointAcceptsClientSecretPostTransport() {
        Fixture fixture = new Fixture(query -> Optional.of(new RegisteredResourceContractSnapshot(
                POST_CLIENT_ID, "tenant-a", 1L, Collections.emptyList())));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/registered-resources");
        request.addParameter("client_id", POST_CLIENT_ID);
        request.addParameter("client_secret", POST_CLIENT_SECRET);

        ResponseEntity<Map<String, Object>> response = fixture.controller().registeredResources(request);

        assertEquals(HttpStatus.OK, response.getStatusCode(), "D1：client_secret_post 直连可用");
        assertEquals(0, ((java.util.List<?>) response.getBody().get("resources")).size(),
                "0 绑定的合法应用下发空契约");
    }

    private static MockHttpServletRequest basicRequest(String clientId, String clientSecret,
                                                       String ifNoneMatch) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth/registered-resources");
        request.addHeader("Authorization", "Basic " + Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8)));
        if (ifNoneMatch != null) {
            request.addHeader("If-None-Match", ifNoneMatch);
        }
        return request;
    }

    /**
     * 端点装配夹具：真实框架认证/渲染件 + 可编排的契约查询。
     */
    private static final class Fixture {

        private final RegisteredResourceContractController controller;

        private Fixture(java.util.function.Function<String, Optional<RegisteredResourceContractSnapshot>> query) {
            InMemoryRegisteredClientRepository clients = new InMemoryRegisteredClientRepository(
                    java.util.Arrays.asList(basicClient(), postClient()));
            RegisteredResourceContractService service = new RegisteredResourceContractService(
                    query::apply, audiencePolicyReader());
            ApolloProtocolFailureRenderingConfiguration rendering = new ApolloProtocolFailureRenderingConfiguration();
            TokenEndpointRenderer renderer = AuthorizationServerWebCoreInfrastructureFactory
                    .tokenEndpointRenderer(rendering.apolloIamResponsePolicies(
                            rendering.apolloProtocolErrorCatalog()));
            this.controller = new RegisteredResourceContractController(service,
                    new DelegatingClientAuthenticationProvider(
                            java.util.Arrays.asList(
                                    new com.github.sparkzxl.iam.server.client.auth.ClientSecretBasicAuthenticationProvider(
                                            clients, new DefaultClientSecretVerifier(false, true)),
                                    new ClientSecretPostAuthenticationProvider(clients,
                                            new DefaultClientSecretVerifier(false, true)))),
                    AuthorizationServerEventPublisher.NO_OP, renderer);
        }

        private RegisteredResourceContractController controller() {
            return controller;
        }

        private static ProtocolPlaneAudiencePolicyReader audiencePolicyReader() {
            return () -> "required-resource";
        }

        private static RegisteredClient basicClient() {
            return RegisteredClient.builder(CLIENT_ID)
                    .clientSecretHash(DefaultClientSecretVerifier.sha256(CLIENT_SECRET))
                    .clientAuthenticationMethod("client_secret_basic")
                    .attributes(Collections.<String, Object>singletonMap("tenant_id", "tenant-a"))
                    .build();
        }

        private static RegisteredClient postClient() {
            return RegisteredClient.builder(POST_CLIENT_ID)
                    .clientSecretHash(DefaultClientSecretVerifier.sha256(POST_CLIENT_SECRET))
                    .clientAuthenticationMethod("client_secret_post")
                    .attributes(Collections.<String, Object>singletonMap("tenant_id", "tenant-a"))
                    .build();
        }
    }
}
