package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 权威世代读取不从请求上下文或资料版本推算，存储错误向上传播。 */
class AdministrationCredentialGenerationQueryTest {
    private final ExplicitTenantUserMapper users = mock(ExplicitTenantUserMapper.class);
    private final AdministrationCredentialGenerationQuery query = new AdministrationCredentialGenerationQuery(users);

    @Test
    void readsEveryTimeAndDoesNotCacheOrSwallowFailures() {
        when(users.selectCurrentCredentialGeneration("tenant-a", 42L)).thenReturn(51L, 52L, null, 0L)
                .thenThrow(new IllegalStateException("isolated store failure"));
        assertThat(query.currentGeneration("tenant-a", "42")).isEqualTo(51L);
        assertThat(query.currentGeneration("tenant-a", "42")).isEqualTo(52L);
        assertThat(query.currentGeneration("tenant-a", "42")).isZero();
        assertThat(query.currentGeneration("tenant-a", "42")).isZero();
        assertThatThrownBy(() -> query.currentGeneration("tenant-a", "42")).isInstanceOf(IllegalStateException.class);
        verify(users, times(5)).selectCurrentCredentialGeneration("tenant-a", 42L);
    }

    @Test
    void rejectsAmbiguousOrUnboundSubjectsBeforeDatabaseAccess() {
        for (String subject : new String[]{null, "", "0", "-1", "042", " 42", "+42", "42 ", "9223372036854775808"}) {
            assertThat(query.currentGeneration("tenant-a", subject)).isZero();
        }
        assertThat(query.currentGeneration(null, "42")).isZero();
        assertThat(query.currentGeneration("", "42")).isZero();
        verifyNoInteractions(users);
    }
}
