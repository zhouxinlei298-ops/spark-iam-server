package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.onboarding.command.EnterpriseInitializationCommand;
import org.apollo.oauth.administration.principal.application.model.EnterpriseUserRegisterDTO;
import org.apollo.oauth.administration.principal.application.model.EnterpriseVO;
import org.apollo.oauth.administration.principal.application.service.EnterpriseService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EnterpriseOnboardingBoundaryTest {
    @Test
    void standaloneOnboardingPreservesOriginalSingleServiceTransactionAndReturnsOnlyReference() {
        EnterpriseService service = mock(EnterpriseService.class);
        EnterpriseVO entity = new EnterpriseVO();
        entity.setId(7L);
        entity.setEnterpriseName("enterprise");
        when(service.registerEnterpriseUser(any())).thenReturn(entity);
        EnterpriseOnboardingAdministrationOperationsDubboImpl provider = new EnterpriseOnboardingAdministrationOperationsDubboImpl(service);
        assertEquals(7L, provider.onboardEnterprise(OnboardEnterpriseCommand.builder()
                .userId(1L).userName("alice").enterprise(EnterpriseInitializationCommand.builder()
                        .enterpriseName("enterprise").socialCreditCode("credit").build()).build()).getId());
        ArgumentCaptor<EnterpriseUserRegisterDTO> input = ArgumentCaptor.forClass(EnterpriseUserRegisterDTO.class);
        verify(service).registerEnterpriseUser(input.capture());
        assertEquals(1L, input.getValue().getUserId());
        assertEquals("enterprise", input.getValue().getEnterprise().getEnterpriseName());
        assertEquals("credit", input.getValue().getEnterprise().getSocialCreditCode());
        verifyNoMoreInteractions(service);
    }

    @Test
    void enterpriseCrudCannotReintroduceCrossResourceRegistration() {
        assertFalse(java.util.Arrays.stream(EnterpriseAdministrationOperations.class.getMethods())
                .anyMatch(method -> method.getName().equals("registerEnterpriseUser")));
        assertThrows(ClassNotFoundException.class, () -> Class.forName(
                "org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseUserRegisterCommand"));
    }
}
