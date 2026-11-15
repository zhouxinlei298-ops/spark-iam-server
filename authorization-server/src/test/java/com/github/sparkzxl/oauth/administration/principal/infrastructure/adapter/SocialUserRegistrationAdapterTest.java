package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialUserRegistrationCommand;
import com.github.sparkzxl.oauth.administration.shared.contract.sociallogin.SocialRegisteredUserSnapshot;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SocialUserRegistrationAdapterTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final UserCenterProtectionOperations protection = mock(UserCenterProtectionOperations.class);
    private final SocialUserRegistrationAdapter adapter = new SocialUserRegistrationAdapter(repository, protection);

    @BeforeEach
    void protectionExecutesBusinessWrite() {
        lenient().doAnswer(invocation -> {
            ProtectionBusinessMutation mutation = invocation.getArgument(3);
            mutation.execute(null);
            return null;
        }).when(protection).save(any(User.class), eq("tenant-a"), anyLong(), any());
    }

    @Test
    void protectedWritePreservesRegistrationFieldsAndReturnsSavedIdentity() {
        when(repository.save(any(User.class))).thenReturn(true);
        SocialRegisteredUserSnapshot snapshot = adapter.register(command("13800000000", "alice@example.test"));
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(protection).save(user.capture(), eq("tenant-a"), anyLong(), any());
        verify(repository).save(user.getValue());
        assertThat(user.getValue().getId()).isNotNull();
        assertThat(user.getValue().getPassword()).isNotBlank();
        assertThat(user.getValue().getUserCode()).isNotBlank();
        assertThat(user.getValue().getRbacModel()).isEqualTo("RBAC1");
        assertThat(user.getValue().getUserType()).isEqualTo("third_party");
        assertThat(user.getValue().getStatus()).isTrue();
        assertThat(user.getValue().getPhoneNumber()).isEqualTo("13800000000");
        assertThat(user.getValue().getEmail()).isEqualTo("alice@example.test");
        assertThat(snapshot.getId()).isEqualTo(user.getValue().getId());
        assertThat(snapshot.getUsername()).isEqualTo("social_alice");
        assertThat(snapshot.getTenantId()).isEqualTo("tenant-a");
    }

    @Test
    void blankContactIsNotPassedToProtectionAsRealContactData() {
        when(repository.save(any(User.class))).thenReturn(true);
        adapter.register(command("  ", ""));
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        verify(protection).save(user.capture(), eq("tenant-a"), anyLong(), any());
        assertThat(user.getValue().getPhoneNumber()).isNull();
        assertThat(user.getValue().getEmail()).isNull();
    }

    @Test
    void falsePersistenceResultCannotReturnRegisteredIdentity() {
        when(repository.save(any(User.class))).thenReturn(false);
        assertThatThrownBy(() -> adapter.register(command(null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to persist auto-registered social user")
                .hasRootCauseMessage("Auto-registered social user could not be saved");
    }

    @Test
    void protectionFailureCannotWriteUnprotectedUser() {
        doThrow(new IllegalStateException("protection unavailable")).when(protection)
                .save(any(User.class), eq("tenant-a"), anyLong(), any());
        assertThatThrownBy(() -> adapter.register(command(null, null)))
                .isInstanceOf(IllegalStateException.class).hasRootCauseMessage("protection unavailable");
        verifyNoInteractions(repository);
    }

    private SocialUserRegistrationCommand command(String phone, String email) {
        return SocialUserRegistrationCommand.builder().tenantId("tenant-a").username("social_alice")
                .displayName("Alice").rbacModel("RBAC1").userType("third_party")
                .email(email).phoneNumber(phone).avatarUrl("https://avatar.example/a.png").build();
    }
}
