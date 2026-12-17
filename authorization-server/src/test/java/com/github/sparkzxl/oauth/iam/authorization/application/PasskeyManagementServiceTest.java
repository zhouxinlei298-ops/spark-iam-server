package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.observability.IamMetricsRecorder;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStatusTransition;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes;
import com.github.sparkzxl.iam.webauthn.WebAuthnOperation;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicy;
import com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import com.github.sparkzxl.iam.webauthn.YubicoRelyingPartyFactory;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import com.github.sparkzxl.core.support.BizException;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyConfigurationException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * PasskeyManagement服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class PasskeyManagementServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime FIXED_TIMESTAMP =
            LocalDateTime.ofInstant(FIXED_INSTANT, ZoneId.systemDefault());
    private final WebAuthnCeremonyService ceremonyService =
            new WebAuthnCeremonyService(new YubicoRelyingPartyFactory(), (tenant, client, operation) -> WebAuthnPolicy.builder().maxCredentialsPerUser(10).userVerification(operation == WebAuthnOperation.SECOND_FACTOR_VERIFICATION ? WebAuthnPolicy.UserVerification.REQUIRED : WebAuthnPolicy.UserVerification.PREFERRED).build(), IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP);
    @Mock
    private WebAuthnRelyingPartyPort relyingPartyPort;
    @Mock
    private WebAuthnCredentialStore credentialStore;
    @Mock
    private WebAuthnCredentialLifecycleStore lifecycleStore;
    @Mock
    private WebAuthnChallengeStore challengeStore;
    @Mock
    private CurrentSubjectProvider subjectProvider;
    @Mock
    private PasskeyCredentialRepository credentialRepository;
    @Mock
    private RecoveryCodeRepository recoveryCodeRepository;
    @Mock
    private UserVerificationCredentialRepository verificationCredentialRepository;
    @Mock
    private com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnOptionsReader optionsReader;

    @Test
    void managementOperationsFailClosedWithoutAuthenticatedContext() {
        when(subjectProvider.currentSubject())
                .thenThrow(new IllegalStateException("Authenticated request context is required"));

        PasskeyManagementService service = service();

        assertThatIllegalStateException().isThrownBy(() -> service.list())
                .withMessage("Authenticated request context is required");
        verifyNoInteractions(relyingPartyPort, credentialStore, challengeStore, credentialRepository,
                recoveryCodeRepository, verificationCredentialRepository);
    }

    @Test
    void registrationBindsChallengeToCurrentTenantUserAndClient() {
        bindSubject("tenant-a", "42", "client-a");
        WebAuthnRpConfiguration configuration = configuration("tenant-a", "client-a");
        when(relyingPartyPort.resolve(TenantId.of("tenant-a"), "client-a")).thenReturn(Optional.of(configuration));
        when(credentialStore.findActiveByUser(TenantId.of("tenant-a"), "42"))
                .thenReturn(Collections.emptyList());
        when(challengeStore.create(any(WebAuthnChallengeRecord.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(optionsReader.read(any())).thenReturn(Collections.singletonMap("challenge", "AQID"));

        PasskeyManagementService.PasskeyRegistrationOptions result = service().startRegistration();

        assertThat(result.getChallengeId()).isNotBlank();
        assertThat(result.getPublicKey()).containsEntry("challenge", "AQID");
        verify(optionsReader).read(any());
        org.mockito.ArgumentCaptor<WebAuthnChallengeRecord> challenge =
                org.mockito.ArgumentCaptor.forClass(WebAuthnChallengeRecord.class);
        verify(challengeStore).create(challenge.capture());
        assertThat(challenge.getValue().tenantId()).isEqualTo("tenant-a");
        assertThat(challenge.getValue().userId()).isEqualTo("42");
        assertThat(challenge.getValue().clientId()).isEqualTo("client-a");
        assertThat(challenge.getValue().rpId()).isEqualTo("login.example.com");
        assertThat(challenge.getValue().allowedOriginsSnapshot()).contains("https://login.example.com");
    }

    @Test
    void registrationFailsClosedWhenRelyingPartyConfigurationIsMissingOrInvalid() {
        bindSubject("tenant-a", "42", "client-a");
        when(relyingPartyPort.resolve(TenantId.of("tenant-a"), "client-a")).thenReturn(Optional.empty());

        assertThatExceptionOfType(PasskeyConfigurationException.class)
                .isThrownBy(() -> service().startRegistration())
                .withMessage("当前客户端未启用 Passkey，请检查租户客户端配置");

        when(relyingPartyPort.resolve(TenantId.of("tenant-a"), "client-a"))
                .thenThrow(new IllegalArgumentException("origin must be an exact HTTPS origin"));

        PasskeyConfigurationException failure = catchThrowableOfType(() -> service().startRegistration(),
                PasskeyConfigurationException.class);
        assertThat(failure).hasMessage("Passkey RP 配置无效，请检查 RP ID 与 origins");
        assertThat(failure.getCause()).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("origin must be an exact HTTPS origin");
    }

    @Test
    void registrationRejectsBeforeChallengeCreationWhenCredentialLimitIsReached() {
        bindSubject("tenant-a", "42", "client-a");
        when(relyingPartyPort.resolve(TenantId.of("tenant-a"), "client-a"))
                .thenReturn(Optional.of(configuration("tenant-a", "client-a")));
        when(credentialStore.findActiveByUser(TenantId.of("tenant-a"), "42"))
                .thenReturn(IntStream.range(0, 10)
                        .mapToObj(ignored -> webAuthnCredential())
                        .collect(Collectors.toList()));

        WebAuthnProtocolException failure = catchThrowableOfType(() -> service().startRegistration(),
                WebAuthnProtocolException.class);

        assertThat(failure.getErrorCode()).isEqualTo(WebAuthnErrorCodes.CREDENTIAL_LIMIT_REACHED);
        verify(challengeStore, never()).create(any(WebAuthnChallengeRecord.class));
    }

    @Test
    void registrationContinuesWhenActiveCredentialCountIsBelowLimit() {
        bindSubject("tenant-a", "42", "client-a");
        when(relyingPartyPort.resolve(TenantId.of("tenant-a"), "client-a"))
                .thenReturn(Optional.of(configuration("tenant-a", "client-a")));
        when(credentialStore.findActiveByUser(TenantId.of("tenant-a"), "42"))
                .thenReturn(IntStream.range(0, 9)
                        .mapToObj(ignored -> webAuthnCredential())
                        .collect(Collectors.toList()));
        when(challengeStore.create(any(WebAuthnChallengeRecord.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(optionsReader.read(any())).thenReturn(Collections.singletonMap("challenge", "AQID"));

        PasskeyManagementService.PasskeyRegistrationOptions result = service().startRegistration();

        assertThat(result.getChallengeId()).isNotBlank();
        verify(challengeStore).create(any(WebAuthnChallengeRecord.class));
    }

    @Test
    void firstRegistrationUsesAStableUserHandleAcrossRequests() {
        byte[] first = PasskeyManagementService.stableUserHandle("tenant-a", "42");
        byte[] second = PasskeyManagementService.stableUserHandle("tenant-a", "42");
        byte[] other = PasskeyManagementService.stableUserHandle("tenant-a", "43");

        assertThat(first).hasSize(32).isEqualTo(second);
        assertThat(first).isNotEqualTo(other);
    }

    @Test
    void listExposesRegistrationMetadataWithoutSensitiveMaterial() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findForManagementByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(readModelCredential()));

        List<PasskeyManagementService.PasskeyCredentialView> result = service().list();

        assertThat(result).hasSize(1);
        PasskeyManagementService.PasskeyCredentialView view = result.get(0);
        assertThat(view.getAaguid()).isEqualTo("00000000-0000-0000-0000-000000000000");
        assertThat(view.getAttestationType()).isEqualTo("NONE");
        assertThat(view.getAttestationFormat()).isEqualTo("none");
        assertThat(view.getTransports()).isEqualTo("internal,hybrid");
        assertThat(view.getCloneWarningAt()).isEqualTo(FIXED_TIMESTAMP);
    }

    @Test
    void renameRejectsCrossTenantOrCrossUserUpdateWhenScopedPredicateMatchesNothing() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.rename(7L, "tenant-a", 42L, "Laptop", FIXED_INSTANT)).thenReturn(false);

        assertThat(service().rename(7L, "Laptop")).isFalse();

        verify(credentialRepository).rename(7L, "tenant-a", 42L, "Laptop", FIXED_INSTANT);
    }

    @Test
    void revokeRejectsCrossTenantOrCrossUserCredentialAsUnknown() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Arrays.asList(credential(7L, "ACTIVE"), credential(8L, "ACTIVE")));

        assertThat(service().revoke(9L)).isFalse();

        verify(lifecycleStore, never()).transitionStatus(any(WebAuthnCredentialStatusTransition.class));
    }

    @Test
    void revokeFailsClosedBeforeUpdateWhenItWouldRemoveLastPasskey() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(0);
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.SMS_OTP.value()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().revoke(7L))
                .isInstanceOf(BizException.class)
                .hasFieldOrPropertyWithValue("errorCode", "IAM_PASSKEY_LAST_RECOVERY_METHOD_REQUIRED")
                .hasMessage("这是最后一个 Passkey，请先绑定 TOTP 或生成恢复码后再撤销");

        verifyNoInteractions(lifecycleStore);
    }

    @Test
    void revokeAllowsRemovingTheLastPasskeyWhenUnusedRecoveryCodesExist() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(3);
        lifecycleReturns("ACTIVE", "REVOKED");

        assertThat(service().revoke(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "REVOKED");
        verifyNoInteractions(verificationCredentialRepository);
    }

    @Test
    void revokeAllowsRemovingTheLastPasskeyWhenActiveTotpBindingExists() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(0);
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(activeVerificationCredential(VerificationMethod.TOTP.value())));
        lifecycleReturns("ACTIVE", "REVOKED");

        assertThat(service().revoke(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "REVOKED");
        verify(verificationCredentialRepository, never())
                .findActive("tenant-a", 42L, VerificationMethod.SMS_OTP.value());
    }

    @Test
    void revokeAllowsRemovingTheLastPasskeyWhenActiveSmsBindingExists() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(0);
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.SMS_OTP.value()))
                .thenReturn(Optional.of(activeVerificationCredential(VerificationMethod.SMS_OTP.value())));
        lifecycleReturns("ACTIVE", "REVOKED");

        assertThat(service().revoke(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "REVOKED");
    }

    @Test
    void listShowsManageableCredentialsAndHidesRevokedTerminalState() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findForManagementByUser("tenant-a", 42L))
                .thenReturn(Arrays.asList(credential(7L, "REVOKED"), credential(8L, "ACTIVE"),
                        credential(9L, "DISABLED")));

        assertThat(service().list()).extracting(PasskeyManagementService.PasskeyCredentialView::getId)
                .containsExactly(8L, 9L);
    }

    @Test
    void revokeOfAlreadyRevokedCredentialIsIdempotentInsteadOfReportingTheLastPasskeyGuard() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Arrays.asList(credential(7L, "REVOKED"), credential(8L, "ACTIVE")));

        assertThat(service().revoke(7L)).isFalse();

        verifyNoInteractions(lifecycleStore);
    }

    @Test
    void revokeAllowsRemovingOneOfSeveralActiveCredentials() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Arrays.asList(credential(7L, "ACTIVE"), credential(8L, "ACTIVE")));
        lifecycleReturns("ACTIVE", "REVOKED");

        assertThat(service().revoke(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "REVOKED");
    }

    @Test
    void disableMovesOwnedActiveCredentialThroughLifecyclePort() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        // D6（051 评审修复）：停用最后一个 Passkey 需要其它步进可达因子兜底（此处为 ACTIVE TOTP）。
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(0);
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.of(activeVerificationCredential(VerificationMethod.TOTP.value())));
        lifecycleReturns("ACTIVE", "DISABLED");

        assertThat(service().disable(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "DISABLED");
    }

    @Test
    void disableAllowsWhenAnotherActivePasskeyRemains() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Arrays.asList(credential(7L, "ACTIVE"), credential(8L, "ACTIVE")));
        lifecycleReturns("ACTIVE", "DISABLED");

        assertThat(service().disable(7L)).isTrue();

        verifyTargetTransition("ACTIVE", "DISABLED");
    }

    @Test
    void disableRejectsRemovingTheLastReachableFactorWithoutAlternative() {
        bindSubject("tenant-a", "42", "client-a");
        // D6（051 评审修复）：停用路径此前无最后因子守卫——"先停 Passkey 再停 TOTP"
        // 可顺序绕过；现在与撤销同等守卫，无 TOTP/SMS/恢复码兜底时拒绝。
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(0);
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.TOTP.value()))
                .thenReturn(Optional.empty());
        when(verificationCredentialRepository.findActive("tenant-a", 42L, VerificationMethod.SMS_OTP.value()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().disable(7L))
                .isInstanceOf(ArgumentException.class)
                .hasMessageContaining("不能停用最后一个生效验证因子");

        verifyNoInteractions(lifecycleStore);
    }

    @Test
    void disableReturnsFalseWhenCredentialChangesBeforeCasUpdate() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "ACTIVE")));
        // D6（051 评审修复）：守卫先于生命周期端口，需有其它步进可达因子兜底才能到达 CAS 冲突分支。
        when(recoveryCodeRepository.countActive("tenant-a", 42L)).thenReturn(1);
        when(lifecycleStore.findOwned(any(TenantId.class), eq("42"), any(byte[].class)))
                .thenReturn(Optional.of(webAuthnCredential("ACTIVE")));
        when(lifecycleStore.transitionStatus(any(WebAuthnCredentialStatusTransition.class)))
                .thenReturn(Optional.empty());

        assertThat(service().disable(7L)).isFalse();
    }

    @Test
    void enableMovesOwnedDisabledCredentialThroughLifecyclePort() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "DISABLED")));
        lifecycleReturns("DISABLED", "ACTIVE");

        assertThat(service().enable(7L)).isTrue();

        verifyTargetTransition("DISABLED", "ACTIVE");
    }

    @Test
    void lifecycleOperationsRejectWrongSourceStateBeforeThePortIsCalled() {
        bindSubject("tenant-a", "42", "client-a");
        when(credentialRepository.findByUser("tenant-a", 42L))
                .thenReturn(Collections.singletonList(credential(7L, "DISABLED")));

        assertThat(service().disable(7L)).isFalse();

        verifyNoInteractions(lifecycleStore);
    }

    private PasskeyManagementService service() {
        return new PasskeyManagementService(ceremonyService, relyingPartyPort, credentialStore,
                lifecycleService(), challengeStore, credentialRepository, recoveryCodeRepository,
                verificationCredentialRepository, Clock.fixed(FIXED_INSTANT, ZoneId.systemDefault()),
                subjectProvider, optionsReader);
    }

    private WebAuthnCredentialLifecycleService lifecycleService() {
        return new WebAuthnCredentialLifecycleService(lifecycleStore,
                IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP);
    }

    private void lifecycleReturns(String sourceStatus, String targetStatus) {
        when(lifecycleStore.findOwned(any(TenantId.class), eq("42"), any(byte[].class)))
                .thenReturn(Optional.of(webAuthnCredential(sourceStatus)));
        when(lifecycleStore.transitionStatus(any(WebAuthnCredentialStatusTransition.class)))
                .thenReturn(Optional.of(webAuthnCredential(targetStatus)));
    }

    private void verifyTargetTransition(String expectedStatus, String targetStatus) {
        ArgumentCaptor<WebAuthnCredentialStatusTransition> captor =
                ArgumentCaptor.forClass(WebAuthnCredentialStatusTransition.class);
        verify(lifecycleStore).transitionStatus(captor.capture());
        assertThat(captor.getValue().expectedStatus()).isEqualTo(expectedStatus);
        assertThat(captor.getValue().targetStatus()).isEqualTo(targetStatus);
    }

    private static VerificationCredential activeVerificationCredential(String method) {
        return new VerificationCredential(11L, "tenant-a", 42L, method, "DEFAULT",
                VerificationCredential.STATUS_ACTIVE, method, null, null, null,
                FIXED_TIMESTAMP, FIXED_TIMESTAMP, 0, null);
    }

    private void bindSubject(String tenantId, String subject, String clientId) {
        when(subjectProvider.currentSubject())
                .thenReturn(new AuthenticatedSubject(Long.parseLong(subject), tenantId, clientId, "alice", "Alice"));
    }

    private static PasskeyCredential credential(long id, String status) {
        return new PasskeyCredential(id, "tenant-a", 42L, "Y3JlZGVudGlhbC1h", "Laptop", "login.example.com", status,
                FIXED_TIMESTAMP, FIXED_TIMESTAMP, true, true, false, null, null, null, null, null);
    }

    private static PasskeyCredential readModelCredential() {
        return new PasskeyCredential(7L, "tenant-a", 42L, "Y3JlZGVudGlhbC1h", "Laptop", "login.example.com",
                "ACTIVE", FIXED_TIMESTAMP, FIXED_TIMESTAMP, true, true, false,
                "00000000-0000-0000-0000-000000000000", "NONE", "none", "internal,hybrid", FIXED_TIMESTAMP);
    }

    private static WebAuthnCredentialRecord webAuthnCredential(String status) {
        byte[] publicKey = new byte[32];
        byte[] credentialId = "credential-a".getBytes(StandardCharsets.US_ASCII);
        for (int index = 0; index < publicKey.length; index++) publicKey[index] = (byte) index;
        return new WebAuthnCredentialRecord("tenant-a", "42", credentialId,
                PasskeyManagementService.stableUserHandle("tenant-a", "42"), publicKey,
                0L, true, true, true, "login.example.com", status, null, null, null, null);
    }

    private static WebAuthnCredentialRecord webAuthnCredential() {
        return webAuthnCredential("ACTIVE");
    }

    private static WebAuthnRpConfiguration configuration(String tenantId, String clientId) {
        return new WebAuthnRpConfiguration(tenantId, clientId, "login.example.com",
                Collections.singleton("https://login.example.com"));
    }
}
