package org.apollo.oauth.iam.interaction.interfaces;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.IamResponseKind;
import com.github.sparkzxl.iam.core.response.IamResponses;
import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * 授权交互Product响应适配器。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class AuthorizationInteractionProductResponseAdapter {

    private final IamResponseWriter responseWriter;

    /**
     * AuthorizationInteractionProductResponseAdapter构造器。
     *
     */
    public AuthorizationInteractionProductResponseAdapter() {
        this(new IamResponseWriter());
    }

    AuthorizationInteractionProductResponseAdapter(IamResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    /**
     * 写入。
     *
     * @param response         响应参数
     * @param protocolResponse 协议响应参数
     */
    public void write(HttpServletResponse response, IamResponse protocolResponse) throws IOException {
        responseWriter.write(response, productResponse(protocolResponse));
    }

    /**
     * 写入Browser重定向。
     *
     * @param response 响应参数
     * @param location location参数
     */
    public void writeBrowserRedirect(HttpServletResponse response, String location) throws IOException {
        responseWriter.write(response, IamResponses.redirect(location));
    }

    private IamResponse productResponse(IamResponse protocolResponse) {
        if (protocolResponse == null || !isRedirect(protocolResponse)) {
            return protocolResponse;
        }
        String location = protocolResponse.headers().get(HttpHeaders.LOCATION);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("location", location);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put(HttpHeaders.CACHE_CONTROL, "no-store");
        return IamResponses.json(200, headers, body);
    }

    private boolean isRedirect(IamResponse response) {
        return response.responseKind() == IamResponseKind.REDIRECT
                && response.status() >= 300
                && response.status() < 400
                && response.headers().containsKey(HttpHeaders.LOCATION)
                && !response.headers().get(HttpHeaders.LOCATION).isEmpty();
    }
}
