package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;

/**
 * 交互授权Resumer。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface InteractionAuthorizationResumer {

    /**
     * 恢复。
     *
     * @param context   上下文参数
     * @param csrfToken csrf令牌参数
     * @param identity  身份参数
     * @return 处理结果
     */
    IamResponse resume(AuthorizationInteractionContext context, String csrfToken,
                       AuthenticatedIdentity identity);
}
