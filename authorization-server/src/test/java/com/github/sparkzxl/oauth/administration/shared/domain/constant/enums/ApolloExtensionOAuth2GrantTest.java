package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * ApolloExtensionO认证2授权许可测试。
 *
 * @author zhouxinlei
 * @since 2026-08-25
 */
class ApolloExtensionOAuth2GrantTest {

    @Test
    void exposesApolloSpecificThirdLoginGrant() {
        assertEquals("extension_third_login", ApolloExtensionOAuth2Grant.EXTENSION_THIRD_LOGIN.value());
        assertEquals("三方登录", ApolloExtensionOAuth2Grant.displayNameOf("extension_third_login"));
        assertEquals("unknown", ApolloExtensionOAuth2Grant.displayNameOf("unknown"));
    }
}
