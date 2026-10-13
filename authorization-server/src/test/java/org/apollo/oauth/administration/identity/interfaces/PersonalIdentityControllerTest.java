package org.apollo.oauth.administration.identity.interfaces;

import org.apollo.oauth.administration.identity.application.model.PersonalInfo;
import org.apollo.oauth.administration.identity.application.service.PersonalIdentityService;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 个人身份自服务端点契约测试：路径同时被 BFF 会话装配与
 * {@code SparkIamAdminBearerInterceptor} 的"身份级请求"判定依赖，不得随意移动。
 *
 * @author zhouxinlei
 * @since 2026-09-15
 */
class PersonalIdentityControllerTest {

    @Test
    void controllerStaysOnTheIdentitySelfServicePath() {
        RequestMapping mapping = PersonalIdentityController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/admin/personal");

        GetMapping info = null;
        for (java.lang.reflect.Method method : PersonalIdentityController.class.getDeclaredMethods()) {
            GetMapping candidate = method.getAnnotation(GetMapping.class);
            if (candidate != null && "info".equals(method.getName())) {
                info = candidate;
            }
        }
        assertThat(info).isNotNull();
        assertThat(info.value()).containsExactly("/info");
    }

    @Test
    void infoReturnsTheLoggedInSubjectIdentity() {
        PersonalIdentityService service = mock(PersonalIdentityService.class);
        PersonalInfo view = new PersonalInfo();
        when(service.currentIdentity()).thenReturn(view);

        PersonalInfo result = new PersonalIdentityController(service).info();

        assertThat(result).isSameAs(view);
        verify(service).currentIdentity();
    }
}
