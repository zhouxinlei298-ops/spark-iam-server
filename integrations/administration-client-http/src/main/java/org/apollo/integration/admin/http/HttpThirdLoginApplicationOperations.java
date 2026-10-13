package org.apollo.integration.admin.http;

import org.apollo.integration.admin.http.internal.AdministrationPaths;
import org.apollo.integration.admin.http.internal.HttpInvocationExecutor;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;

/**
 * HTTP第三方登录应用Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
public class HttpThirdLoginApplicationOperations implements ThirdLoginApplicationOperations {

    private final HttpInvocationExecutor executor;

    /**
     * HttpThirdLoginApplicationOperations构造器。
     *
     * @param executor executor参数
     */
    public HttpThirdLoginApplicationOperations(HttpInvocationExecutor executor) {
        this.executor = executor;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginApplicationResult save(ThirdLoginApplicationCommand command) {
        return executor.postForObject(AdministrationPaths.THIRD_LOGIN_APPLICATIONS_SAVE, command,
                ThirdLoginApplicationResult.class);
    }
}
