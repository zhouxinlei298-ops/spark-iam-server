package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import java.util.Collections;
import java.util.Iterator;
import java.util.stream.Stream;

import com.github.sparkzxl.iam.spring.web.response.IamResponseWriter;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloInteractionContextRunner;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.SsoSessionEffect;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 授权交互ControllerTest支持类。
 *
 * @author zhouxinlei
 * @since 2026-08-03
 */
final class AuthorizationInteractionControllerTestSupport {

    private AuthorizationInteractionControllerTestSupport() {
    }

    static AuthorizationInteractionController forTesting(AuthorizationInteractionService interactionService,
                                                         ApolloSocialInteractionService socialInteractionService,
                                                         SsoSessionEffect ssoSessionEffect,
                                                         ApolloInteractionContextRunner interactionContextRunner) {
        return forTesting(interactionService, socialInteractionService,
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.security
                        .InMemorySocialInteractionStateIndex(),
                ssoSessionEffect, interactionContextRunner);
    }

    /**
     * 构造带社交 state 索引的控制器（社交回调需要框架 state 与服务端交互的绑定）
     *
     * @param interactionService       交互服务
     * @param socialInteractionService 社交交互服务
     * @param stateIndex               社交 state 索引
     * @param ssoSessionEffect         SSO 会话副作用
     * @param interactionContextRunner 交互上下文执行器
     * @return 控制器
     */
    static AuthorizationInteractionController forTesting(AuthorizationInteractionService interactionService,
                                                         ApolloSocialInteractionService socialInteractionService,
                                                         com.github.sparkzxl.oauth.iam.authorization.domain.repository
                                                                 .SocialInteractionStateIndex stateIndex,
                                                         SsoSessionEffect ssoSessionEffect,
                                                         ApolloInteractionContextRunner interactionContextRunner) {
        return forTesting(interactionService, socialInteractionService, stateIndex,
                ssoSessionEffect, interactionContextRunner, null);
    }

    /**
     * 构造带交互完成回执存储的控制器（回执能力关闭时传 null，行为与现状一致）。
     *
     * @param interactionService       交互服务
     * @param socialInteractionService 社交交互服务
     * @param stateIndex               社交 state 索引
     * @param ssoSessionEffect         SSO 会话副作用
     * @param interactionContextRunner 交互上下文执行器
     * @param completionStore          交互完成回执存储；可为 null
     * @return 控制器
     */
    static AuthorizationInteractionController forTesting(AuthorizationInteractionService interactionService,
                                                         ApolloSocialInteractionService socialInteractionService,
                                                         com.github.sparkzxl.oauth.iam.authorization.domain.repository
                                                                 .SocialInteractionStateIndex stateIndex,
                                                         SsoSessionEffect ssoSessionEffect,
                                                         ApolloInteractionContextRunner interactionContextRunner,
                                                         com.github.sparkzxl.oauth.iam.authorization.application.service
                                                                 .InteractionCompletionStore completionStore) {
        return new AuthorizationInteractionController(interactionService,
                constantProvider(socialInteractionService),
                constantProvider(stateIndex),
                ssoSessionEffect, new AuthorizationInteractionProductResponseAdapter(),
                interactionContextRunner,
                constantProvider(completionStore));
    }

    /**
     * 常量提供方。
     *
     * @param value 值参数
     * @return 处理结果
     */
    private static <T> ObjectProvider<T> constantProvider(T value) {
        return new ObjectProvider<T>() {
            @Override
            public T getObject() {
                return value;
            }

            @Override
            public T getObject(Object... args) {
                return value;
            }

            @Override
            public T getIfAvailable() {
                return value;
            }

            @Override
            public T getIfUnique() {
                return value;
            }

            @Override
            public Iterator<T> iterator() {
                return value != null ? Collections.singletonList(value).iterator()
                        : Collections.<T>emptyIterator();
            }

            @Override
            public Stream<T> stream() {
                return value != null ? Stream.of(value) : Stream.empty();
            }
        };
    }
}
