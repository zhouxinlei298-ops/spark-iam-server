package org.apollo.oauth.administration.sociallogin.application.service;

import java.util.Collections;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserBindingDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserSaveDTO;
import org.apollo.oauth.administration.sociallogin.application.model.ThirdLoginUserVO;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserBindingRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUserBinding;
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
 * 第三方登录用户服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
class ThirdLoginUserServiceImplTest {

    @Mock
    private ThirdLoginUserRepository thirdLoginUserRepository;
    @Mock
    private ThirdLoginUserBindingRepository bindingRepository;

    private ThirdLoginUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ThirdLoginUserServiceImpl(thirdLoginUserRepository, bindingRepository,
                new RequestContextCurrentTenantProvider());
    }

    @Test
    void savePersistsThirdLoginUserThenStructuredBindings() {
        when(thirdLoginUserRepository.save(any(ThirdLoginUser.class))).thenAnswer(invocation -> {
            ThirdLoginUser entity = invocation.getArgument(0);
            entity.setId(10L);
            return true;
        });
        ThirdLoginUserBindingDTO binding = new ThirdLoginUserBindingDTO()
                .setCallbackId("regulatory-platform-com").setUserId(3L);
        ThirdLoginUserSaveDTO request = new ThirdLoginUserSaveDTO()
                .setPlatform("binGovHs").setUuid("ext-1").setBindings(Collections.singletonList(binding));

        assertThat(service.save(request)).isEqualTo(10L);

        ArgumentCaptor<ThirdLoginUser> entityCaptor = ArgumentCaptor.forClass(ThirdLoginUser.class);
        verify(thirdLoginUserRepository).save(entityCaptor.capture());
        assertThat(entityCaptor.getValue().getPlatform()).isEqualTo("binGovHs");
        assertThat(entityCaptor.getValue().getUserData()).isNull();
        assertThat(entityCaptor.getValue().getUserIds()).isNull();
        verify(bindingRepository).replaceBindings(10L, Collections.singletonList(binding));
    }

    @Test
    void getByIdAttachesStructuredBindings() {
        ThirdLoginUser entity = new ThirdLoginUser().setId(10L).setPlatform("binGovHs").setUuid("ext-1");
        ThirdLoginUserBinding binding = new ThirdLoginUserBinding()
                .setId(1L).setThirdLoginUserId(10L)
                .setCallbackId("regulatory-platform-com").setUserId(3L);
        ThirdLoginUserBindingDTO bindingModel = new ThirdLoginUserBindingDTO()
                .setId(1L).setCallbackId("regulatory-platform-com").setUserId(3L);
        when(thirdLoginUserRepository.getById(10L)).thenReturn(entity);
        when(bindingRepository.listByThirdLoginUserId(10L)).thenReturn(Collections.singletonList(binding));
        when(bindingRepository.toBindingModels(Collections.singletonList(binding)))
                .thenReturn(Collections.singletonList(bindingModel));

        ThirdLoginUserVO result = service.getById(10L);

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getBindings()).hasSize(1);
        assertThat(result.getBindings().get(0).getId()).isEqualTo(1L);
        assertThat(result.getBindings().get(0).getCallbackId()).isEqualTo("regulatory-platform-com");
        assertThat(result.getBindings().get(0).getUserId()).isEqualTo(3L);
    }
}
