package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.oauth.application.model.RestrictLoginVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationScopeUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationLoginRestrictionAdapterTest {

    @Mock
    private ApplicationScopeUserService applicationScopeUserService;

    private ApplicationLoginRestrictionAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ApplicationLoginRestrictionAdapter(applicationScopeUserService);
    }

    @Test
    void surfacesRestrictionDecisionFromApplicationScopeUserService() {
        when(applicationScopeUserService.checkUserRestrictLogin("app-1", "alice"))
                .thenReturn(new RestrictLoginVO().setAllowLogin(false));

        assertFalse(adapter.isLoginAllowed("tenant-a", "app-1", "alice"));
        verify(applicationScopeUserService).checkUserRestrictLogin("app-1", "alice");
    }

    @Test
    void allowsWhenApplicationScopeUserServiceAllows() {
        when(applicationScopeUserService.checkUserRestrictLogin("app-1", "alice"))
                .thenReturn(new RestrictLoginVO().setAllowLogin(true));

        assertTrue(adapter.isLoginAllowed("tenant-a", "app-1", "alice"));
    }

    @Test
    void failsClosedWhenTrustedTenantOrApplicationMissing() {
        assertFalse(adapter.isLoginAllowed(null, "app-1", "alice"));
        assertFalse(adapter.isLoginAllowed("tenant-a", " ", "alice"));
        verify(applicationScopeUserService, never()).checkUserRestrictLogin(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }
}
