package com.github.sparkzxl.oauth.administration.principal.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountHttpProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 公开账号入口在副作用前拒绝来源、解析歧义及资源滥用，避免改变其他协议链路。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
class PublicAccountHttpFilterTest {
    /** 合法 JSON 在检查后仍可被 MVC 读取；不更改共享 ObjectMapper。 */
    @Test
    void validRequestIsReplayableAndGlobalMapperIsUnchanged() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        PublicAccountHttpFilter filter = filter(mapper);
        MockHttpServletRequest request = request("{\"method\":\"email\"}");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean called = new AtomicBoolean();
        filter.doFilter(request, response, (input, output) -> {
            assertThat(mapper.readTree(input.getInputStream()).get("method").asText()).isEqualTo("email");
            called.set(true);
        });
        assertThat(called.get()).isTrue();
        assertThat(mapper.getFactory().isEnabled(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION))
                .isFalse();
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
    }

    /** 未登记来源、同站异源、null、重复来源及跨站元数据都拒绝。 */
    @Test
    void rejectsUntrustedAndDuplicateOrigins() throws Exception {
        for (String origin : new String[]{"null", "https://other.example.test", "https://accounts.example.test/",
                "http://accounts.example.test", "https://accounts.example.test:444"}) {
            MockHttpServletRequest request = request("{}");
            request.removeHeader("Origin");
            request.addHeader("Origin", origin);
            assertRejected(request, 403);
        }
        MockHttpServletRequest missing = request("{}");
        missing.removeHeader("Origin");
        assertRejected(missing, 403);
        MockHttpServletRequest duplicate = request("{}");
        duplicate.addHeader("Origin", "https://accounts.example.test");
        assertRejected(duplicate, 403);
        MockHttpServletRequest crossSite = request("{}");
        crossSite.addHeader("Sec-Fetch-Site", "cross-site");
        assertRejected(crossSite, 403);
        MockHttpServletResponse response = new MockHttpServletResponse();
        new PublicAccountHttpFilter(new PublicAccountHttpProperties(), new ObjectMapper())
                .doFilter(request("{}"), response, (input, output) -> { throw new AssertionError("must reject"); });
        assertThat(response.getStatus()).isEqualTo(403);
    }

    /** 重复键、尾部 JSON、嵌套对象、数字到字符串的隐式转换均不能进入应用。 */
    @Test
    void rejectsAmbiguousAndCoercedJson() throws Exception {
        for (String body : new String[]{"{\"method\":\"email\",\"method\":\"password\"}", "{} {}", "[]",
                "{\"password\":42}", "{\"password\":{}}", "{\"password\":[\"x\"]}", "{", "", "null"}) {
            assertRejected(request(body), 400);
        }
    }

    /** 未声明长度的大正文也拒绝；不接受压缩、表单或查询参数覆写。 */
    @Test
    void rejectsOversizedAndWrongTransport() throws Exception {
        MockHttpServletRequest large = request("{\"password\":\"" + new String(new char[9000]).replace('\0', 'x') + "\"}");
        assertRejected(large, 413);
        MockHttpServletRequest encoded = request("{}");
        encoded.addHeader("Content-Encoding", "gzip");
        assertRejected(encoded, 400);
        MockHttpServletRequest query = request("{}");
        query.setQueryString("method=password");
        assertRejected(query, 400);
        MockHttpServletRequest form = request("{}");
        form.setContentType("application/x-www-form-urlencoded");
        assertRejected(form, 400);
    }

    /** 编码路径不能形成第二个弱入口；OAuth 和 BFF 原路径透明通过。 */
    @Test
    void protectsCanonicalBoundaryAndDoesNotTouchOtherProtocols() throws Exception {
        for (String path : new String[]{"/tenant-a/%72egistration/start", "/tenant-a/registration/start;v=1",
                "/tenant-a/registration//start"}) {
            MockHttpServletRequest request = request("{}");
            request.setRequestURI(path);
            assertRejected(request, 400);
        }
        for (String path : new String[]{"/oauth/token", "/bff/login", "/admin/principal/users"}) {
            MockHttpServletRequest request = request("not-json");
            request.setRequestURI(path);
            AtomicBoolean called = new AtomicBoolean();
            filter(new ObjectMapper()).doFilter(request, new MockHttpServletResponse(),
                    (input, output) -> called.set(true));
            assertThat(called.get()).isTrue();
        }
    }

    /** 已有 policy GET 仍为只读且禁止缓存，其他方法不能触发写入。 */
    @Test
    void policyIsReadOnly() throws Exception {
        MockHttpServletRequest request = request("");
        request.setMethod("GET");
        request.setRequestURI("/tenant-a/registration/policy");
        AtomicBoolean called = new AtomicBoolean();
        filter(new ObjectMapper()).doFilter(request, new MockHttpServletResponse(),
                (input, output) -> called.set(true));
        assertThat(called.get()).isTrue();
        request = request("{}");
        request.setMethod("PUT");
        assertRejected(request, 405);
    }

    private static PublicAccountHttpFilter filter(ObjectMapper mapper) {
        PublicAccountHttpProperties properties = new PublicAccountHttpProperties();
        properties.setAllowedOrigins(Collections.singletonList("https://accounts.example.test"));
        return new PublicAccountHttpFilter(properties, mapper);
    }

    private static MockHttpServletRequest request(String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/tenant-a/registration/start");
        request.addHeader("Origin", "https://accounts.example.test");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private static void assertRejected(MockHttpServletRequest request, int expected) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean called = new AtomicBoolean();
        filter(new ObjectMapper()).doFilter(request, response, (input, output) -> called.set(true));
        assertThat(called.get()).isFalse();
        assertThat(response.getStatus()).isEqualTo(expected);
        assertThat(response.getContentAsString()).isEqualTo("{\"message\":\"公开账号请求被拒绝\"}");
    }
}
