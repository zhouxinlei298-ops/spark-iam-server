package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.iam.core.user.CredentialGenerationLookup;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 在线世代撤销适配只有在严格模式装配后可用，并确认权威世代达到固定目标。 */ 
class OnlineGenerationPublicPasswordResetCredentialRevokerTest {
    @SuppressWarnings("unchecked")
    private final ObjectProvider<CredentialGenerationValidator> validators = mock(ObjectProvider.class);
    private final CredentialGenerationValidator validator = mock(CredentialGenerationValidator.class);
    private final CredentialGenerationLookup lookup = mock(CredentialGenerationLookup.class);
    private final OnlineGenerationPublicPasswordResetCredentialRevoker revoker =
            new OnlineGenerationPublicPasswordResetCredentialRevoker(lookup, validators);

    @Test
    void strictModeReadsAuthoritativeGenerationWithoutCacheOrFallback() {
        when(validators.getIfAvailable()).thenReturn(validator);
        when(lookup.currentGeneration("tenant-a", "7")).thenReturn(52L);
        assertThat(revoker.available()).isTrue();
        revoker.revoke("tenant-a", "00000000-0000-0000-0000-000000000001", 7L, 51L, 1L);
        revoker.revoke("tenant-a", "00000000-0000-0000-0000-000000000001", 7L, 52L, 2L);
        when(lookup.currentGeneration("tenant-a", "7")).thenThrow(new IllegalStateException("isolated store failure"));
        assertThatThrownBy(() -> revoker.revoke("tenant-a", "00000000-0000-0000-0000-000000000001",
                7L, 52L, 3L)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void withoutStrictValidatorOrUnreachedTargetItFailsClosed() {
        assertThat(revoker.available()).isFalse();
        assertThatThrownBy(() -> revoker.revoke("tenant-a", "00000000-0000-0000-0000-000000000001",
                7L, 52L, 1L)).isInstanceOf(IllegalStateException.class);
        when(validators.getIfAvailable()).thenReturn(validator);
        when(lookup.currentGeneration("tenant-a", "7")).thenReturn(51L);
        assertThatThrownBy(() -> revoker.revoke("tenant-a", "00000000-0000-0000-0000-000000000001",
                7L, 52L, 1L)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(validator);
    }
}
