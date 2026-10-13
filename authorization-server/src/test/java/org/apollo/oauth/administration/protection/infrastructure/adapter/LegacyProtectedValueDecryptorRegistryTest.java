package org.apollo.oauth.administration.protection.infrastructure.adapter;

import org.apollo.oauth.administration.protection.application.port.LegacyProtectedValueDecryptor;
import org.apollo.oauth.administration.protection.domain.model.LegacyValueSource;
import org.apollo.oauth.administration.protection.infrastructure.config.HistoricalProtectedFieldMigrationProperties;
import org.apollo.protection.api.model.LegacyDecryptResult;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.operation.ProtectionOperationGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Legacy保护值Decryptor注册表测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@ExtendWith(MockitoExtension.class)
class LegacyProtectedValueDecryptorRegistryTest {

    @Mock
    private ProtectionOperationGateway gateway;

    @Test
    void routesEnvelopeSourceThroughProtectedGateway() {
        HistoricalProtectedFieldMigrationProperties properties = new HistoricalProtectedFieldMigrationProperties();
        properties.setLegacySource(LegacyValueSource.ENVELOPE);
        LegacyProtectedValueDecryptorRegistry registry =
                new LegacyProtectedValueDecryptorRegistry(properties, gateway);
        when(gateway.execute(any())).thenReturn(LegacyDecryptResult.builder()
                .plaintext("13800001234").source("ENVELOPE").build());

        LegacyProtectedValueDecryptor decryptor = registry.require(descriptor());
        String plaintext = decryptor.decrypt("adp:v1:ciphertext");

        assertThat(decryptor.ownerType()).isEqualTo("ENTERPRISE_SUBJECT");
        assertThat(decryptor.fieldCode()).isEqualTo("OPEN_BANK_ACCOUNT");
        assertThat(decryptor.source()).isEqualTo("ENVELOPE");
        assertThat(plaintext).isEqualTo("13800001234");
    }

    private ProtectionDescriptor descriptor() {
        return new ProtectionDescriptor("enterpriseSubject", "openBankAccount", "ENTERPRISE_SUBJECT",
                "OPEN_BANK_ACCOUNT", "SUBJECT_WRITE", "TEXT", "TEXT", "EXACT");
    }
}
