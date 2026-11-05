package org.apollo.oauth.administration.principal.interfaces;

import org.apollo.oauth.administration.platform.interfaces.SelfAvatarController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 自助密码变更Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
class SelfPasswordChangeControllerTest {
    @Test
    void fixesSelfServiceRouteAndRejectsIdentityInputsInTheContract() {
        assertThat(SelfPasswordChangeController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/me/password", "/admin/personal/password");
        assertThat(SelfAvatarController.class.getAnnotation(RequestMapping.class).value())
                .containsExactly("/me/avatar", "/admin/personal/avatar");
        assertThat(SelfPasswordChangeController.CodeRequest.class.getDeclaredFields())
                .extracting("name").containsExactly("phoneNumber");
        assertThat(SelfPasswordChangeController.ChangeRequest.class.getDeclaredFields())
                .extracting("name").containsExactlyInAnyOrder("verificationCode", "password");
    }
}
