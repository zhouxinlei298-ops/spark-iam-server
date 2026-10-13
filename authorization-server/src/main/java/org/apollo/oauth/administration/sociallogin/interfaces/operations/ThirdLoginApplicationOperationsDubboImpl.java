package org.apollo.oauth.administration.sociallogin.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationResult;
import org.apollo.oauth.iam.federation.social.login.application.service.ThirdLoginService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 第三方登录应用操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@DubboService
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ThirdLoginApplicationOperationsDubboImpl implements ThirdLoginApplicationOperations {

    private final ThirdLoginService thirdLoginService;

    /**
     * {@inheritDoc}
     */
    @Override
    public ThirdLoginApplicationResult save(ThirdLoginApplicationCommand command) {
        return thirdLoginService.save(command);
    }
}
