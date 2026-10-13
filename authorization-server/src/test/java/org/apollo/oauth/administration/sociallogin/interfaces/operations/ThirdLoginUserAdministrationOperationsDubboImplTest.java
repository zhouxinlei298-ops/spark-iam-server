package org.apollo.oauth.administration.sociallogin.interfaces.operations;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Collections;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountPageQuery;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserAccountResult;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserAccountVO;
import org.apollo.oauth.administration.sociallogin.application.service.ThirdLoginUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 第三方登录用户管理OperationsDubbo实现测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class ThirdLoginUserAdministrationOperationsDubboImplTest {

    @Mock
    private ThirdLoginUserService thirdLoginUserService;

    private ThirdLoginUserAdministrationOperationsDubboImpl operations;

    @BeforeEach
    void setUp() {
        operations = new ThirdLoginUserAdministrationOperationsDubboImpl(thirdLoginUserService);
    }

    @Test
    void accountPageDelegatesToBindingPageQuery() {
        when(thirdLoginUserService.pageAccounts(any(Page.class), any(ThirdLoginUserAccountDTO.class)))
                .thenAnswer(invocation -> {
                    Page<ThirdLoginUserAccountVO> page = invocation.getArgument(0);
                    page.setTotal(1);
                    page.setRecords(Collections.singletonList(new ThirdLoginUserAccountVO()
                            .setId(1L).setBindingId(2L).setCallbackId("regulatory-platform-com")
                            .setUserId(3L).setPlatform("binGovHs").setUuid("ext-1")));
                    return page;
                });

        ThirdLoginUserAccountPageQuery query = ThirdLoginUserAccountPageQuery.builder()
                .current(2).size(1).platform("binGovHs").uuid("ext-1")
                .callbackId("regulatory-platform-com")
                .userIdList(Collections.singletonList(3L)).build();
        PageResult<ThirdLoginUserAccountResult> result = operations.pageThirdLoginUserAccounts(query);

        assertThat(result.getTotal()).isEqualTo(1);
        assertThat(result.getCurrent()).isEqualTo(2);
        assertThat(result.getSize()).isEqualTo(1);
        assertThat(result.getRecords()).hasSize(1);
        assertThat(result.getRecords().get(0).getId()).isEqualTo(1L);
        assertThat(result.getRecords().get(0).getBindingId()).isEqualTo(2L);
        assertThat(result.getRecords().get(0).getCallbackId()).isEqualTo("regulatory-platform-com");
        assertThat(result.getRecords().get(0).getUserId()).isEqualTo(3L);

        ArgumentCaptor<ThirdLoginUserAccountDTO> queryCaptor =
                ArgumentCaptor.forClass(ThirdLoginUserAccountDTO.class);
        verify(thirdLoginUserService).pageAccounts(any(Page.class), queryCaptor.capture());
        assertThat(queryCaptor.getValue().getPlatform()).isEqualTo("binGovHs");
        assertThat(queryCaptor.getValue().getUuid()).isEqualTo("ext-1");
        assertThat(queryCaptor.getValue().getCallbackId()).isEqualTo("regulatory-platform-com");
        assertThat(queryCaptor.getValue().getUserIdList()).containsExactly(3L);
    }
}
