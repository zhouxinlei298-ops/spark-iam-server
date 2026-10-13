package org.apollo.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;
import org.springframework.stereotype.Component;

/**
 * Dubbo第三方登录应用Operations。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Component
@RequiredArgsConstructor
public class DubboThirdLoginApplicationOperations implements ThirdLoginApplicationOperations {

    @DubboReference
    private ThirdLoginApplicationOperations delegate;

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginApplicationResult save(ThirdLoginApplicationCommand command) {
        return delegate.save(command);
    }
}
