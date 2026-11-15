package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.principal.application.model.PersonalInfo;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 身份级自服务查询只信任登录态主体，不读取任何请求侧传入的标识。
 *
 * @author zhouxinlei
 * @since 2026-09-15
 */
class PersonalIdentityServiceImplTest {

    private final UserService userService = mock(UserService.class);
    private final PersonalIdentityServiceImpl service = new PersonalIdentityServiceImpl(userService,
            new RequestContextAuthenticatedUserContext());

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void resolvesTheLoggedInSubjectOnly() {
        RequestLocalContextHolder.setUserId("42");
        PersonalInfo profile = new PersonalInfo().setId(42L).setUserCode("U-42");
        when(userService.getPersonalInfo(42L)).thenReturn(profile);

        PersonalInfo result = service.currentIdentity();

        assertThat(result).isSameAs(profile);
        verify(userService).getPersonalInfo(42L);
    }

    @Test
    void personalInfoOnlyCarriesTheSessionProfileFields() {
        Set<String> fields = Arrays.stream(PersonalInfo.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .map(Field::getName)
                .collect(Collectors.toSet());

        assertThat(fields).containsExactlyInAnyOrder("id", "userCode", "tenantId", "userType", "userTypeName",
                "username", "name", "nickname", "gender", "birthdate", "email", "emailVerified",
                "phoneNumber", "phoneNumberVerified", "avatar", "address", "createdAt");
    }

    @Test
    void failsClosedWithoutALoginContext() {
        RequestLocalContextHolder.remove();
        // 登录态缺失按登录过期处理：全局异常处理器转成 401 语义，前端据此重新发起认证
        assertThatThrownBy(service::currentIdentity)
                .isInstanceOf(LoginExpireException.class);
    }

    @Test
    void failsClosedForNonNumericSubjects() {
        RequestLocalContextHolder.setUserId("federated-subject");

        assertThatThrownBy(() -> service.currentIdentity())
                .isInstanceOf(LoginExpireException.class);
    }
}
