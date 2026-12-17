package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从请求上下文读取当前认证用户
 * </p>
 * <p>
 * 实现 {@link AuthenticatedUserContext} 端口：ThreadLocal 请求上下文（由管理面 Bearer 拦截器写入）是
 * 宿主基础设施细节，只在本类读取；应用层与接口层一律通过端口消费。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
@Component
public class RequestContextAuthenticatedUserContext implements AuthenticatedUserContext {

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredSubject() {
        String subject = RequestLocalContextHolder.getUserId(String.class);
        if (StringUtils.isBlank(subject) || !StringUtils.isNumeric(subject)) {
            throw new LoginExpireException("登录已过期，请重新登录");
        }
        try {
            long userId = Long.parseLong(subject);
            if (userId <= 0L) {
                throw new LoginExpireException("登录已过期，请重新登录");
            }
            return String.valueOf(userId);
        } catch (NumberFormatException exception) {
            throw new LoginExpireException("登录用户身份无效，请重新登录");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Long requiredUserId() {
        String subject = requiredSubject();
        try {
            long userId = Long.parseLong(subject);
            if (userId <= 0L) {
                throw new LoginExpireException("登录已过期，请重新登录");
            }
            return userId;
        } catch (NumberFormatException exception) {
            throw new LoginExpireException("登录用户身份无效，请重新登录");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredPrincipalName() {
        String subject = requiredSubject();
        String principalName = RequestLocalContextHolder.getAccount();
        return StringUtils.isNotBlank(principalName) ? principalName : subject;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredTenantId() {
        String tenantId = RequestLocalContextHolder.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            throw new LoginExpireException("登录租户上下文缺失，请重新登录");
        }
        return tenantId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String currentUserType() {
        return OauthContextHolder.current()
                .map(context -> context.attribute("userType"))
                .map(String::valueOf)
                .orElse(null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String operatorName() {
        return StringUtils.defaultIfBlank(RequestLocalContextHolder.getName(), "");
    }
}
