package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 身份级别自服务查询实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15
 */
@Service
public class PersonalIdentityServiceImpl implements PersonalIdentityService {

    private final UserService userService;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * 创建身份级别自服务查询服务。
     *
     * @param userService              用户查询服务
     * @param authenticatedUserContext 认证用户上下文
     * @throws IllegalArgumentException userService 为空时抛出
     */
    public PersonalIdentityServiceImpl(UserService userService, AuthenticatedUserContext authenticatedUserContext) {
        if (userService == null) {
            throw new IllegalArgumentException("userService must not be null");
        }
        if (authenticatedUserContext == null) {
            throw new IllegalArgumentException("authenticatedUserContext must not be null");
        }
        this.userService = userService;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PersonalInfo currentIdentity() {
        // 走个人资料专用查询：不加载 RBAC 等管理面数据，掩码邮箱/手机号由受保护字段读投影回填。
        return userService.getPersonalInfo(authenticatedUserContext.requiredUserId());
    }
}
