package org.apollo.oauth.administration.protection;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.apollo.oauth.administration.access.application.model.RBACDTO;
import org.apollo.oauth.administration.api.protection.ProtectedFieldPurpose;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.identity.application.model.UserSaveDTO;
import org.apollo.oauth.administration.identity.application.model.UserVO;
import org.apollo.oauth.administration.identity.application.service.UserService;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService;
import org.apollo.oauth.bootstrap.IamServerApplication;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.protection.embedded.audit.LoggingOperationAuditWriter;
import org.apollo.protection.embedded.client.EmbeddedDataProtectionClient;
import org.apollo.protection.protection.domain.port.OperationAuditPort;
import org.apollo.protection.sdk.DataProtectionClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 保护字段EmbeddedBusinessE2E测试。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@SpringBootTest(
        classes = IamServerApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "server.port=0",
                "logging.config=classpath:protection/logback-embedded-e2e.xml",
                "spring.cloud.nacos.discovery.enabled=false",
                "spring.cloud.service-registry.auto-registration.enabled=false",
                "dubbo.enabled=false",
                "dubbo.registry.address=N/A",
                "dubbo.metadata-report.address=N/A",
                "dubbo.protocol.port=-1",
                "dubbo.application.qos-enable=false",
                "seata.enabled=false"
        })
@ActiveProfiles("local")
@Transactional
@EnabledIfEnvironmentVariable(named = "APOLLO_UCENTER_PROTECTION_E2E", matches = "true")
class ProtectedFieldEmbeddedBusinessE2ETest {

    @Autowired
    private UserService userService;

    @Autowired
    private ProtectedFieldRevealApplicationService revealService;

    @Autowired
    private ProtectedFieldValueRepository protectedFieldValueRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DataProtectionClient dataProtectionClient;

    @Autowired
    private OperationAuditPort operationAuditPort;

    @AfterEach
    void clearRequestContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void saveExactQueryAndRevealUseInProcessEmbeddedPipeline() {
        assertThat(dataProtectionClient).isInstanceOf(EmbeddedDataProtectionClient.class);
        assertThat(operationAuditPort).isInstanceOf(LoggingOperationAuditWriter.class);

        RequestLocalContextHolder.setTenantId("master");
        String unique = Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
        String username = "embedded_e2e_" + unique;
        String rawPhone = "139" + String.format("%08d", Math.abs(System.currentTimeMillis() % 100_000_000L));
        String rawEmail = "embedded-e2e-" + unique.toLowerCase(Locale.ROOT) + "@example-invalid.test";
        Long userId = null;
        try {
            userId = userService.save(newUser(username, rawPhone, rawEmail));
            final Long savedUserId = userId;
            assertThat(savedUserId).isNotNull();

            assertStoredValuesAreProtected(username, savedUserId, rawPhone, rawEmail);

            UserVO found = userService.getByPhoneNumber(rawPhone);
            assertThat(found).as("embedded exact index must resolve the synthetic user").isNotNull();
            assertThat(found.getId()).isEqualTo(savedUserId);
            assertThat(found.getPhoneNumber())
                    .isNotBlank()
                    .isEqualTo(rawPhone.substring(0, 3) + "****" + rawPhone.substring(7));
            assertThat(found.getEmail())
                    .isNotBlank()
                    .startsWith(rawEmail.substring(0, 1))
                    .endsWith("@example-invalid.test")
                    .doesNotContain(rawEmail.substring(0, rawEmail.indexOf('@')));
            assertThat(found.getPhoneNumber()).doesNotContain(rawPhone);

            ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
            command.setTenantId("master");
            command.setGatewayCaller("apollo-auth-server");
            command.setRequesterCaller("embedded-e2e");
            command.setOwnerType("USER");
            command.setOwnerIds(Collections.singletonList(savedUserId));
            command.setFieldCodes(Arrays.asList("PHONE", "EMAIL"));
            command.setPurpose(ProtectedFieldPurpose.SEND_NOTIFICATION);
            command.setReason("business embedded protection end-to-end verification");
            command.setCorrelationId("embedded-e2e-" + unique);

            ProtectedFieldRevealResult revealed = revealService.reveal(command);
            assertThat(revealed).isNotNull();
            assertThat(revealed.getItems()).hasSize(2);
            assertThat(revealed.getItems())
                    .allSatisfy(item -> {
                        assertThat(item.getErrorCode().name()).isEqualTo("OK");
                        assertThat(item.getOwnerId()).isEqualTo(savedUserId);
                    });
            assertThat(revealed.getItems())
                    .extracting(org.apollo.oauth.administration.api.protection.ProtectedFieldRevealItemResult::getFieldCode)
                    .containsExactlyInAnyOrder("PHONE", "EMAIL");
            assertThat(revealed.getItems())
                    .extracting(org.apollo.oauth.administration.api.protection.ProtectedFieldRevealItemResult::getValue)
                    .containsExactlyInAnyOrder(rawPhone, rawEmail);
        } finally {
            RequestLocalContextHolder.remove();
        }
    }

    private UserSaveDTO newUser(String username, String rawPhone, String rawEmail) {
        UserSaveDTO dto = new UserSaveDTO()
                .setUserType("master")
                .setRbacModel("RBAC0")
                .setUsername(username)
                .setName("Embedded E2E")
                .setNickname(username)
                .setPassword("Embed" + UUID.randomUUID().toString().replace("-", "") + "!A1")
                .setEmail(rawEmail)
                .setPhoneNumber(rawPhone)
                .setStatus(true);
        dto.setRbacData(new RBACDTO().setRbac0(new org.apollo.oauth.administration.access.application.model.RBAC0DTO()));
        return dto;
    }

    private void assertStoredValuesAreProtected(String username, Long userId, String rawPhone, String rawEmail) {
        org.apollo.oauth.administration.identity.infrastructure.entity.User storedUser =
                userRepository.getByTenantIdAndUsername("master", username);
        assertThat(storedUser).isNotNull();
        assertThat(storedUser.getPhoneNumber()).startsWith("adp:v1:").doesNotContain(rawPhone);
        assertThat(storedUser.getEmail()).startsWith("adp:v1:").doesNotContain(rawEmail);

        List<ProtectedFieldValue> projections = protectedFieldValueRepository.list(
                "master", "USER", Collections.singletonList(userId));
        assertThat(projections).hasSize(2);
        assertThat(projections)
                .extracting(ProtectedFieldValue::getFieldCode)
                .containsExactlyInAnyOrder("PHONE", "EMAIL");
        assertThat(projections)
                .allSatisfy(value -> {
                    assertThat(value.getProviderId()).isEqualTo("gm-sm4-envelope");
                    assertThat(value.getKeyVersion()).isEqualTo(1);
                    assertThat(value.getProfileVersion()).isEqualTo(1);
                    assertThat(value.getEqIdx()).isNotBlank();
                    assertThat(value.getMaskedValue()).isNotBlank();
                    assertThat(value.getEqIdx()).doesNotContain(rawPhone).doesNotContain(rawEmail);
                    assertThat(value.getMaskedValue()).doesNotContain(rawPhone).doesNotContain(rawEmail);
                });
    }
}
