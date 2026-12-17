package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.model.RestrictLoginVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationScopeUserService;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;
import org.springframework.stereotype.Component;

/**
 * 将应用授权用户名单与「限制登录」开关适配为登录准入查询。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-16
 */
@Component
@RequiredArgsConstructor
public class ApplicationLoginRestrictionAdapter implements ApplicationLoginRestrictionQuery {

    private final ApplicationScopeUserService applicationScopeUserService;

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isLoginAllowed(String tenantId, String appId, String username) {
        if (StringUtils.isBlank(tenantId) || StringUtils.isBlank(appId)) {
            return false;
        }
        RestrictLoginVO result = applicationScopeUserService.checkUserRestrictLogin(appId, username);
        return result != null && result.isAllowLogin();
    }
}
