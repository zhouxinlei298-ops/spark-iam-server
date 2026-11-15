package com.github.sparkzxl.oauth.administration.principal.interfaces;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeCodeRequest;
import com.github.sparkzxl.oauth.administration.principal.application.service.SelfContactChangeApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 联系方式自服务控制器契约测试
 * </p>
 * <p>锁定独立路径与请求契约：控制器和 DTO 都不接受前端用户 ID 或租户 ID。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
class SelfContactChangeControllerTest {

    private final SelfContactChangeApplicationService service =
            mock(SelfContactChangeApplicationService.class);
    private final SelfContactChangeController controller = new SelfContactChangeController(service);

    @Test
    void controllerStaysOnTheDedicatedContactPath() {
        RequestMapping mapping = SelfContactChangeController.class.getAnnotation(RequestMapping.class);

        assertThat(mapping).isNotNull();
        assertThat(mapping.value()).containsExactly("/me/contact");
        assertThat(postPaths()).containsExactlyInAnyOrder("/phone/code", "/phone", "/email/code", "/email");
    }

    @Test
    void delegatesContactOperationsWithoutASubjectField() {
        PhoneNumberChangeCodeRequest phoneCode = new PhoneNumberChangeCodeRequest();
        phoneCode.setPhoneNumber("13800001111");
        when(service.sendPhoneNumberChangeCode(phoneCode)).thenReturn(true);
        EmailAddressChangeRequest emailChange = new EmailAddressChangeRequest();
        emailChange.setEmail("new.person@example.test");
        emailChange.setCode("123456");
        when(service.changeEmailAddress(emailChange)).thenReturn(true);

        assertThat(controller.sendPhoneNumberChangeCode(phoneCode)).isTrue();
        assertThat(controller.changeEmailAddress(emailChange)).isTrue();

        verify(service).sendPhoneNumberChangeCode(phoneCode);
        verify(service).changeEmailAddress(emailChange);
    }

    @Test
    void requestContractsDoNotAcceptUserIdOrTenantId() {
        List<String> forbidden = Arrays.asList("id", "userId", "tenantId", "subject");
        Class<?>[] requests = {
                PhoneNumberChangeCodeRequest.class,
                com.github.sparkzxl.oauth.administration.principal.application.model.PhoneNumberChangeRequest.class,
                EmailAddressChangeRequest.class,
                com.github.sparkzxl.oauth.administration.principal.application.model.EmailAddressChangeCodeRequest.class
        };
        for (Class<?> request : requests) {
            List<String> names = Arrays.stream(request.getDeclaredFields())
                    .map(Field::getName)
                    .collect(Collectors.toList());
            assertThat(names).doesNotContainAnyElementsOf(forbidden);
        }
    }

    private List<String> postPaths() {
        return Arrays.stream(SelfContactChangeController.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(PostMapping.class))
                .filter(mapping -> mapping != null)
                .flatMap(mapping -> Arrays.stream(mapping.value()))
                .collect(Collectors.toList());
    }
}
