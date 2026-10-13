package org.apollo.integration.admin.dubbo;

import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAdministrationOperations;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Dubbo第三方登录用户管理Operations测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class DubboThirdLoginUserAdministrationOperationsTest {

    @Mock
    private ThirdLoginUserAdministrationOperations delegate;

    private DubboThirdLoginUserAdministrationOperations operations;

    @BeforeEach
    void setUp() {
        operations = new DubboThirdLoginUserAdministrationOperations();
        org.springframework.test.util.ReflectionTestUtils.setField(operations, "delegate", delegate);
    }

    @Test
    void byParamDelegatesToServer() {
        ThirdLoginUserQuery query = ThirdLoginUserQuery.builder()
                .platform("binGovHs").mobile("13800138000").build();
        ThirdLoginUserResult expected = ThirdLoginUserResult.builder()
                .id(1L).platform("binGovHs").mobile("13800138000").build();
        when(delegate.getThirdLoginUserByParam(query)).thenReturn(expected);

        ThirdLoginUserResult result = operations.getThirdLoginUserByParam(query);

        assertThat(result).isSameAs(expected);
        verify(delegate).getThirdLoginUserByParam(query);
    }

    @Test
    void pageAndDeleteDelegateToServer() {
        ThirdLoginUserPageQuery query = ThirdLoginUserPageQuery.builder().current(1).size(10).build();
        PageResult<ThirdLoginUserResult> expected = PageResult.of(
                java.util.Collections.singletonList(ThirdLoginUserResult.builder().id(1L).build()), 1, 1, 10);
        when(delegate.pageThirdLoginUsers(query)).thenReturn(expected);

        assertThat(operations.pageThirdLoginUsers(query)).isSameAs(expected);
        when(delegate.deleteThirdLoginUserById(1L)).thenReturn(true);
        assertThat(operations.deleteThirdLoginUserById(1L)).isTrue();

        verify(delegate).pageThirdLoginUsers(query);
        verify(delegate).deleteThirdLoginUserById(1L);
    }

    @Test
    void accountPageDelegatesToServer() {
        ThirdLoginUserAccountPageQuery query = ThirdLoginUserAccountPageQuery.builder()
                .current(2).size(1).callbackId("regulatory-platform-com").build();
        PageResult<ThirdLoginUserAccountResult> expected = PageResult.of(
                java.util.Collections.singletonList(ThirdLoginUserAccountResult.builder()
                        .id(1L).bindingId(2L).userId(3L).build()), 1, 2, 1);
        when(delegate.pageThirdLoginUserAccounts(query)).thenReturn(expected);

        assertThat(operations.pageThirdLoginUserAccounts(query)).isSameAs(expected);

        verify(delegate).pageThirdLoginUserAccounts(query);
    }
}
