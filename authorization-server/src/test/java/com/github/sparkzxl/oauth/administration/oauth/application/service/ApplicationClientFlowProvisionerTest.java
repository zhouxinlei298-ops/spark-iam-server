package com.github.sparkzxl.oauth.administration.oauth.application.service;

import java.util.List;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientFlowBindingRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientFlowBinding;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantFlowSelectionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantFlowSelection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ApplicationClientFlowProvisionerTest {
    @Mock
    private ApplicationClientFlowBindingRepository applicationClientFlowBindingRepository;

    @Test
    void bindsBrowserAndDirectGrantOnlyForTheClientGrantsThatRequireThem() {
        ApplicationClientFlowProvisioner provisioner = new ApplicationClientFlowProvisioner(applicationClientFlowBindingRepository);
        Application application = new Application().setTenantId("tenant-a").setAppId("app-a");

        provisioner.bindClient(application, new ApplicationClient().setGrantTypes("authorization_code client_credentials"));
        provisioner.bindClient(application, new ApplicationClient().setGrantTypes("extension_password extension_ca"));

        ArgumentCaptor<ApplicationClientFlowBinding> bindingCaptor = ArgumentCaptor.forClass(ApplicationClientFlowBinding.class);
        verify(applicationClientFlowBindingRepository, times(2)).save(bindingCaptor.capture());
        List<ApplicationClientFlowBinding> bindings = bindingCaptor.getAllValues();
        assertTrue(bindings.stream().anyMatch(binding -> "browser".equals(binding.getFlowType())));
        assertTrue(bindings.stream().anyMatch(binding -> "direct-grant".equals(binding.getFlowType())));
        assertTrue(bindings.stream().allMatch(b -> "INHERIT_TENANT".equals(b.getSelectionMode())));
        assertEquals(2, bindings.size());
    }

}
