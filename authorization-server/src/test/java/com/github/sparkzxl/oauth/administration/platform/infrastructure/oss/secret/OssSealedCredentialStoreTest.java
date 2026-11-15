package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import java.util.HashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssSealedCredentialMapper;
import com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * OSS密封凭证Store测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class OssSealedCredentialStoreTest {
    @Test
    void independentInstancesReadCiphertextAndRejectSubstitutionAndTampering() {
        Map<String, String> database = new HashMap<>();
        OssSealedCredentialMapper persistence = mock(OssSealedCredentialMapper.class);
        when(persistence.insertEnvelope(anyString(), anyString())).thenAnswer(call -> {
            database.put(call.getArgument(0), call.getArgument(1));
            return 1;
        });
        when(persistence.findEnvelope(anyString())).thenAnswer(call -> database.get(call.getArgument(0)));
        OssSealedCredentialStore writer = store(persistence);
        OssSealedCredentialStore reader = store(persistence);
        String ref = writer.save(new OssCredentials("test-access", "test-secret"));
        assertThat(reader.read(ref).getSecretKey()).isEqualTo("test-secret");
        String envelope = database.get(ref);
        assertThat(envelope).startsWith("k1.").doesNotContain("test-access", "test-secret");
        String substituted = "sealed:0123456789abcdef0123456789abcdef";
        database.put(substituted, envelope);
        assertThatThrownBy(() -> reader.read(substituted))
                .isInstanceOf(OssCredentialException.class)
                .hasMessage("CREDENTIAL_INVALID_DOCUMENT");
        database.put(ref, envelope + "x");
        assertThatThrownBy(() -> reader.read(ref)).isInstanceOf(OssCredentialException.class);
        database.remove(ref);
        assertThatThrownBy(() -> reader.read(ref))
                .isInstanceOf(OssCredentialException.class)
                .hasMessage("CREDENTIAL_RECORD_NOT_FOUND");
    }

    private OssSealedCredentialStore store(OssSealedCredentialMapper persistence) {
        return new OssSealedCredentialStore(persistence, new SecurityKeyringConfiguration().ossCredentialSealer(
                KeyringTestSupport.registry(SecurityKeyPurpose.OSS_CREDENTIAL_SEALING, KeyringTestSupport.material("oss-db-test"))));
    }
}
