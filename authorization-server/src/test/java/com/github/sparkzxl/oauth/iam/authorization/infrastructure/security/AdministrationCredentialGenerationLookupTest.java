package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator;
import java.time.Instant;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CredentialGenerationQuery;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 管理面稳定契约和框架校验器间的严格绑定与存储失败语义。 */
class AdministrationCredentialGenerationLookupTest {
    @Test
    void rejectsOldFutureAndUnknownGenerationsAndPropagatesStoreFailure() {
        CredentialGenerationQuery query = mock(CredentialGenerationQuery.class);
        OnlineCredentialGenerationValidator validator = new OnlineCredentialGenerationValidator(
                new AdministrationCredentialGenerationLookup(query));
        when(query.currentGeneration("tenant-a", "42")).thenReturn(52L);
        assertThat(validator.isCurrent(identity(51L))).isFalse();
        assertThat(validator.isCurrent(identity(52L))).isTrue();
        assertThat(validator.isCurrent(identity(53L))).isFalse();
        assertThat(validator.isCurrent(identity(null))).isFalse();
        when(query.currentGeneration("tenant-a", "42")).thenThrow(new IllegalStateException("isolated store failure"));
        assertThatThrownBy(() -> validator.isCurrent(identity(52L))).isInstanceOf(IllegalStateException.class);
    }

    private AuthenticatedIdentity identity(Long generation) {
        return new AuthenticatedIdentity(new IdentityPrincipal("42", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap()), Collections.emptySet(), Instant.now(),
                Collections.emptyMap(), generation);
    }
}
