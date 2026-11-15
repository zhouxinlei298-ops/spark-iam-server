package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * <p>
 * 请求上下文认证用户端口实现测试
 * </p>
 * <p>
 * 固定主体/账号/租户解析、账号空值回退与缺失上下文的 fail-closed 语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
class RequestContextAuthenticatedUserContextTest {

    private final RequestContextAuthenticatedUserContext context = new RequestContextAuthenticatedUserContext();

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void resolvesSubjectUserIdPrincipalAndTenant() {
        RequestLocalContextHolder.setUserId("42");
        RequestLocalContextHolder.setAccount("alice");
        RequestLocalContextHolder.setTenantId("tenant-a");

        assertThat(context.requiredSubject()).isEqualTo("42");
        assertThat(context.requiredUserId()).isEqualTo(42L);
        assertThat(context.requiredPrincipalName()).isEqualTo("alice");
        assertThat(context.requiredTenantId()).isEqualTo("tenant-a");
    }

    @Test
    void principalFallsBackToSubjectWhenAccountIsBlank() {
        RequestLocalContextHolder.setUserId("42");

        assertThat(context.requiredPrincipalName()).isEqualTo("42");
    }

    @Test
    void missingSubjectFailsAsLoginExpire() {
        assertThatThrownBy(context::requiredUserId)
                .isInstanceOf(LoginExpireException.class);
    }

    @Test
    void zeroSubjectFailsAsLoginExpire() {
        RequestLocalContextHolder.setUserId("0");

        assertThatThrownBy(context::requiredSubject)
                .isInstanceOf(LoginExpireException.class);
        assertThatThrownBy(context::requiredUserId)
                .isInstanceOf(LoginExpireException.class);
    }

    @Test
    void nonNumericSubjectFailsAsLoginExpire() {
        RequestLocalContextHolder.setUserId("federated-subject");

        assertThatThrownBy(context::requiredSubject)
                .isInstanceOf(LoginExpireException.class);
        assertThatThrownBy(context::requiredUserId)
                .isInstanceOf(LoginExpireException.class);
    }

    @Test
    void missingTenantFailsAsLoginExpire() {
        RequestLocalContextHolder.setUserId("42");

        assertThatThrownBy(context::requiredTenantId)
                .isInstanceOf(LoginExpireException.class);
    }
}
