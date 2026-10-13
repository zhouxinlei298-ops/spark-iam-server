package org.apollo.oauth.iam.federation.social.login.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import java.net.URI;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 社交回调URI工厂。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
public class SocialCallbackUriFactory {

    private final AuthorizationServerWebSettings webSettings;

    /**
     * SocialCallbackUriFactory构造器。
     *
     * @param webSettings Web设置参数
     */
    public SocialCallbackUriFactory(AuthorizationServerWebSettings webSettings) {
        this.webSettings = webSettings;
    }

    /**
     * 交互回调URI。
     *
     * @return 字符串结果
     */
    public String interactionCallbackUri() {
        return callbackUri("/oauth/interactions/social/callback");
    }

    private String callbackUri(String path) {
        String issuer = StringUtils.removeEnd(StringUtils.defaultIfBlank(
                webSettings.issuer(), null), "/");
        ArgumentAssert.notBlank(issuer, "SparkIAM issuer不能为空");
        URI issuerUri = URI.create(issuer);
        if (!"https".equalsIgnoreCase(issuerUri.getScheme()) && !isLocalhost(issuerUri)) {
            throw new IllegalStateException("Social login callback issuer must use HTTPS");
        }
        return issuer + path;
    }

    private boolean isLocalhost(URI issuerUri) {
        return "http".equalsIgnoreCase(issuerUri.getScheme())
                && ("localhost".equalsIgnoreCase(issuerUri.getHost())
                || "127.0.0.1".equals(issuerUri.getHost())
                || "::1".equals(issuerUri.getHost()));
    }
}
