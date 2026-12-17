package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.core.support.BizException;
import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyStart;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleAction;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleCommand;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException;
import com.github.sparkzxl.iam.webauthn.WebAuthnRegistrationContext;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import com.github.sparkzxl.iam.webauthn.WebAuthnUserIdentity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.PasskeyConfigurationException;
import com.github.sparkzxl.oauth.iam.authorization.application.model.PasskeyRegistrationCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnOptionsReader;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredentialInventory;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.PasskeyCredentialRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.UserVerificationCredentialRepository;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 已登录用户的 Passkey 凭据管理服务。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 16:30:00
 */
@Service
public class PasskeyManagementService {

    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(2);
    private static final String LIFECYCLE_POLICY_VERSION = "apollo-passkey-lifecycle-v1";

    private final WebAuthnCeremonyService ceremonyService;
    private final WebAuthnRelyingPartyPort relyingPartyPort;
    private final WebAuthnCredentialStore credentialStore;
    private final WebAuthnCredentialLifecycleService lifecycleService;
    private final WebAuthnChallengeStore challengeStore;
    private final PasskeyCredentialRepository credentialRepository;
    private final RecoveryCodeRepository recoveryCodeRepository;
    private final UserVerificationCredentialRepository verificationCredentialRepository;
    private final Clock clock;
    private final CurrentSubjectProvider subjectProvider;
    private final WebAuthnOptionsReader optionsReader;

    /**
     * 创建 Passkey 凭据管理服务。
     *
     * @param ceremonyService                  WebAuthn ceremony 服务
     * @param relyingPartyPort                 RP 配置端口
     * @param credentialStore                  WebAuthn 凭据存储
     * @param lifecycleService                 WebAuthn 凭据生命周期服务
     * @param challengeStore                   WebAuthn挑战记录 存储
     * @param credentialRepository             Passkey 凭据仓储
     * @param recoveryCodeRepository           恢复码仓储
     * @param verificationCredentialRepository 附加验证凭据仓储
     * @param clock                            时间源
     * @param subjectProvider                  当前受信主体端口
     * @param optionsReader                    WebAuthn options 读取端口
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public PasskeyManagementService(WebAuthnCeremonyService ceremonyService,
                                    WebAuthnRelyingPartyPort relyingPartyPort,
                                    WebAuthnCredentialStore credentialStore,
                                    WebAuthnCredentialLifecycleService lifecycleService,
                                    WebAuthnChallengeStore challengeStore,
                                    PasskeyCredentialRepository credentialRepository,
                                    RecoveryCodeRepository recoveryCodeRepository,
                                    UserVerificationCredentialRepository verificationCredentialRepository,
                                    Clock clock,
                                    CurrentSubjectProvider subjectProvider,
                                    WebAuthnOptionsReader optionsReader) {
        this.ceremonyService = Objects.requireNonNull(ceremonyService, "ceremonyService must not be null");
        this.relyingPartyPort = Objects.requireNonNull(relyingPartyPort, "relyingPartyPort must not be null");
        this.credentialStore = Objects.requireNonNull(credentialStore, "credentialStore must not be null");
        this.lifecycleService = Objects.requireNonNull(lifecycleService, "lifecycleService must not be null");
        this.challengeStore = Objects.requireNonNull(challengeStore, "challengeStore must not be null");
        this.credentialRepository = Objects.requireNonNull(credentialRepository,
                "credentialRepository must not be null");
        this.recoveryCodeRepository = Objects.requireNonNull(recoveryCodeRepository,
                "recoveryCodeRepository must not be null");
        this.verificationCredentialRepository = Objects.requireNonNull(verificationCredentialRepository,
                "verificationCredentialRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.subjectProvider = Objects.requireNonNull(subjectProvider, "subjectProvider must not be null");
        this.optionsReader = Objects.requireNonNull(optionsReader, "optionsReader must not be null");
    }

    /**
     * 开始注册。
     *
     * @return 处理结果
     */
    public PasskeyRegistrationOptions startRegistration() {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        WebAuthnRpConfiguration configuration = configuration(current);
        WebAuthnRegistrationContext registration = registrationContext(current);
        String interactionId = managementInteractionId(current.userId());
        WebAuthnCeremonyStart start = ceremonyService.startRegistration(configuration, credentialStore,
                challengeStore, registration, interactionId, CHALLENGE_TTL);
        return new PasskeyRegistrationOptions(start.challengeId(), optionsReader.read(start.optionsJson()),
                start.expiresAt().toEpochMilli());
    }

    /**
     * 完成注册。
     *
     * @param command command参数
     * @return 处理结果
     */
    public PasskeyCredentialView completeRegistration(PasskeyRegistrationCommand command) {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        WebAuthnCredentialRecord created = ceremonyService.finishRegistration(configuration(current), credentialStore,
                challengeStore, registrationContext(current), managementInteractionId(current.userId()), command.proof());
        Optional<PasskeyCredential> credential = credentialRepository.findByCredentialId(current.tenantId(),
                current.userId(), base64Url(created.credentialId()));
        String deviceName = deviceName(command.deviceName());
        if (!credential.isPresent() || !credential.get().optionalId().isPresent()
                || !credentialRepository.rename(credential.get().optionalId().get(), current.tenantId(),
                current.userId(), deviceName, now())) {
            throw new IllegalStateException("Passkey credential was not persisted");
        }
        return view(credential.get(), deviceName);
    }

    /**
     * 列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<PasskeyCredentialView> list() {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        // 返回可管理凭据：DISABLED 仍可重新启用或撤销；REVOKED 是终态，不再暴露到管理列表。
        return credentialRepository.findForManagementByUser(current.tenantId(), current.userId())
                .stream().filter(credential -> PasskeyCredential.STATUS_ACTIVE.equals(credential.status())
                        || PasskeyCredential.STATUS_DISABLED.equals(credential.status()))
                .map(PasskeyManagementService::view).collect(Collectors.toList());
    }

    /**
     * 重命名。
     *
     * @param id         主键ID
     * @param deviceName 设备名称参数
     * @return 是否成功
     */
    public boolean rename(long id, String deviceName) {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        return credentialRepository.rename(id, current.tenantId(), current.userId(), deviceName(deviceName), now());
    }

    /**
     * 停用当前主体归属的生效凭据。
     *
     * @param id 凭据主键
     * @return 迁移成功时返回 {@code true}
     */
    public boolean disable(long id) {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        PasskeyCredential target = manageableCredential(current, id);
        if (target == null || !PasskeyCredential.STATUS_ACTIVE.equals(target.status())) {
            return false;
        }
        // D6（051 评审修复）：停用与撤销同等守卫——没有其它步进可达因子（TOTP/SMS_OTP 或
        // 其它生效 Passkey）时拒绝停用最后一个生效 Passkey，堵住"先停 Passkey 再停 TOTP"
        // 顺序绕过最后因子守卫的路径。
        if (!new PasskeyCredentialInventory(credentialRepository.findByUser(
                current.tenantId(), current.userId()))
                .canRevoke(target, hasAlternativeRecoveryMethod(current))) {
            throw new ArgumentException("不能停用最后一个生效验证因子，请先绑定其他因子或联系管理员线下处理");
        }
        return transition(current, target, WebAuthnCredentialLifecycleAction.DISABLE,
                PasskeyCredential.STATUS_DISABLED);
    }

    /**
     * 启用当前主体归属的停用凭据。
     *
     * @param id 凭据主键
     * @return 迁移成功时返回 {@code true}
     */
    public boolean enable(long id) {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        PasskeyCredential target = manageableCredential(current, id);
        if (target == null || !PasskeyCredential.STATUS_DISABLED.equals(target.status())) {
            return false;
        }
        return transition(current, target, WebAuthnCredentialLifecycleAction.ENABLE,
                PasskeyCredential.STATUS_ACTIVE);
    }

    /**
     * 撤销。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    public boolean revoke(long id) {
        AuthenticatedSubject current = subjectProvider.currentSubject();
        PasskeyCredential target = manageableCredential(current, id);
        if (target == null) {
            return false;
        }
        // 守卫只作用于生效中的凭据：已停用凭据不再减少可用认证方式，撤销时不需要恢复路径兜底。
        if (target.isActive()
                && !new PasskeyCredentialInventory(credentialRepository.findByUser(
                current.tenantId(), current.userId()))
                .canRevoke(target, hasAlternativeRecoveryMethod(current))) {
            // 最后凭据保护保留；用可区分业务错误码替代裸 IllegalStateException，
            // 避免「参数校验失败」（A0415）掩盖真实前置条件，前端按该码给出可操作提示。
            throw new BizException("IAM_PASSKEY_LAST_RECOVERY_METHOD_REQUIRED",
                    "这是最后一个 Passkey，请先绑定 TOTP 或生成恢复码后再撤销");
        }
        return transition(current, target, WebAuthnCredentialLifecycleAction.REVOKE,
                PasskeyCredential.STATUS_REVOKED);
    }

    private PasskeyCredential manageableCredential(AuthenticatedSubject current, long id) {
        return credentialRepository.findByUser(current.tenantId(), current.userId()).stream()
                .filter(credential -> Objects.equals(credential.id(), id)
                        && (PasskeyCredential.STATUS_ACTIVE.equals(credential.status())
                        || PasskeyCredential.STATUS_DISABLED.equals(credential.status())))
                .findFirst().orElse(null);
    }

    private boolean transition(AuthenticatedSubject current,
                               PasskeyCredential target,
                               WebAuthnCredentialLifecycleAction action,
                               String targetStatus) {
        WebAuthnCredentialLifecycleCommand command = command(current, target, action);
        try {
            WebAuthnCredentialRecord updated = transition(command);
            return targetStatus.equals(updated.status());
        } catch (WebAuthnProtocolException exception) {
            // 状态在读取后发生变化时保持幂等失败；安全并发冲突不应泄漏为 500。
            return false;
        }
    }

    private WebAuthnCredentialRecord transition(WebAuthnCredentialLifecycleCommand command) {
        if (WebAuthnCredentialLifecycleAction.DISABLE == command.action()) {
            return lifecycleService.disable(command);
        }
        if (WebAuthnCredentialLifecycleAction.ENABLE == command.action()) {
            return lifecycleService.enable(command);
        }
        return lifecycleService.revoke(command);
    }

    private WebAuthnCredentialLifecycleCommand command(AuthenticatedSubject current, PasskeyCredential target,
                                                       WebAuthnCredentialLifecycleAction action) {
        byte[] credentialId = Base64.getUrlDecoder().decode(target.credentialId());
        return WebAuthnCredentialLifecycleCommand.of(TenantId.of(current.tenantId()),
                String.valueOf(current.userId()), credentialId, current.clientId(), target.rpId(),
                LIFECYCLE_POLICY_VERSION, action);
    }

    /**
     * 判断主体是否仍持有 Passkey 之外的恢复路径。
     *
     * <p>口径与安全设置页的「恢复方式」一致：未使用的恢复码，或已生效的 TOTP、短信验证绑定。
     * 密码属于基线登录方式，不计入；无可恢复路径时不得放行撤销最后一个 Passkey。</p>
     *
     * @param current 当前受信主体
     * @return 仍存在其它恢复路径时返回 {@code true}
     */
    private boolean hasAlternativeRecoveryMethod(AuthenticatedSubject current) {
        if (recoveryCodeRepository.countActive(current.tenantId(), current.userId()) > 0) {
            return true;
        }
        return verificationCredentialRepository
                .findActive(current.tenantId(), current.userId(), VerificationMethod.TOTP.value()).isPresent()
                || verificationCredentialRepository
                .findActive(current.tenantId(), current.userId(), VerificationMethod.SMS_OTP.value()).isPresent();
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private WebAuthnRpConfiguration configuration(AuthenticatedSubject current) {
        try {
            return relyingPartyPort.resolve(TenantId.of(current.tenantId()), current.clientId())
                    .orElseThrow(() -> new PasskeyConfigurationException(
                            "当前客户端未启用 Passkey，请检查租户客户端配置"));
        } catch (IllegalArgumentException exception) {
            throw new PasskeyConfigurationException("Passkey RP 配置无效，请检查 RP ID 与 origins", exception);
        }
    }

    private WebAuthnRegistrationContext registrationContext(AuthenticatedSubject current) {
        List<WebAuthnCredentialRecord> records = credentialStore.findActiveByUser(
                TenantId.of(current.tenantId()), String.valueOf(current.userId()));
        return WebAuthnRegistrationContext.of(webAuthnUser(current, records), records);
    }

    private WebAuthnUserIdentity webAuthnUser(AuthenticatedSubject current,
                                              List<WebAuthnCredentialRecord> records) {
        byte[] userHandle = records.isEmpty()
                ? stableUserHandle(current.tenantId(), String.valueOf(current.userId()))
                : records.get(0).userHandle();
        return new WebAuthnUserIdentity(String.valueOf(current.userId()), current.accountName(),
                current.resolvedDisplayName(), userHandle);
    }

    /**
     * 为首次注册生成稳定的用户句柄。
     *
     * <p>WebAuthn 注册 options 与完成注册是两个 HTTP 请求；若首次注册每次生成随机句柄，
     * 完成阶段无法复用浏览器实际收到的 user.id，后续发现式登录也无法按句柄定位主体。
     * 因此首次句柄由租户与主体标识做单向摘要得到，后续凭据复用已持久化句柄。</p>
     *
     * @param tenantId 租户 ID
     * @param userId   主体标识
     * @return 32 字节稳定句柄
     */
    static byte[] stableUserHandle(String tenantId, String userId) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(
                    ("apollo-passkey:" + tenantId + ":" + userId).getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static String managementInteractionId(long userId) {
        return "passkey-management:" + userId;
    }

    private static String deviceName(String value) {
        return PasskeyCredential.normalizedDeviceName(value);
    }

    private static String base64Url(byte[] value) {
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static PasskeyCredentialView view(PasskeyCredential credential) {
        return new PasskeyCredentialView(credential.id(), credential.deviceName(), credential.rpId(),
                credential.status(), credential.lastUsedAt(), credential.createdAt(), credential.backupEligible(),
                credential.backupState(), credential.cloneWarning(), credential.aaguid(),
                credential.attestationType(), credential.attestationFormat(), credential.transports(),
                credential.cloneWarningAt());
    }

    private static PasskeyCredentialView view(PasskeyCredential credential, String deviceName) {
        return new PasskeyCredentialView(credential.id(), deviceName, credential.rpId(), credential.status(),
                credential.lastUsedAt(), credential.createdAt(), credential.backupEligible(),
                credential.backupState(), credential.cloneWarning(), credential.aaguid(),
                credential.attestationType(), credential.attestationFormat(), credential.transports(),
                credential.cloneWarningAt());
    }

    /**
     * Passkey注册选项。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class PasskeyRegistrationOptions {
        private final String challengeId;
        private final Map<String, Object> publicKey;
        private final long expiresAt;

        /**
         * PasskeyRegistrationOptions构造器。
         *
         * @param challengeId 挑战ID
         * @param publicKey   公开键参数
         * @param expiresAt   过期时间参数
         */
        public PasskeyRegistrationOptions(String challengeId, Map<String, Object> publicKey, long expiresAt) {
            this.challengeId = challengeId;
            this.publicKey = Collections.unmodifiableMap(publicKey);
            this.expiresAt = expiresAt;
        }

        /**
         * 获取挑战ID。
         *
         * @return 字符串结果
         */
        public String getChallengeId() {
            return challengeId;
        }

        /**
         * 获取公开键。
         *
         * @return 键值对结果
         */
        public Map<String, Object> getPublicKey() {
            return publicKey;
        }

        /**
         * 获取过期时间。
         *
         * @return 受影响行数
         */
        public long getExpiresAt() {
            return expiresAt;
        }
    }

    /**
     * Passkey凭证View。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class PasskeyCredentialView {
        private final Long id;
        private final String deviceName;
        private final String rpId;
        private final String status;
        private final LocalDateTime lastUsedAt;
        private final LocalDateTime createdAt;
        private final boolean backupEligible;
        private final boolean backupState;
        private final boolean cloneWarning;
        private final String aaguid;
        private final String attestationType;
        private final String attestationFormat;
        private final String transports;
        private final LocalDateTime cloneWarningAt;

        /**
         * PasskeyCredentialView构造器。
         *
         * @param id                主键ID
         * @param deviceName        设备名称参数
         * @param rpId              RPID
         * @param status            状态
         * @param lastUsedAt        最近Used时间参数
         * @param createdAt         创建时间
         * @param backupEligible    backupEligible参数
         * @param backupState       backupState参数
         * @param cloneWarning      cloneWarning参数
         * @param aaguid            aaguid参数
         * @param attestationType   attestation类型参数
         * @param attestationFormat attestationFormat参数
         * @param transports        transports参数
         * @param cloneWarningAt    cloneWarning时间参数
         */
        public PasskeyCredentialView(Long id, String deviceName, String rpId, String status, LocalDateTime lastUsedAt,
                                     LocalDateTime createdAt, boolean backupEligible, boolean backupState,
                                     boolean cloneWarning, String aaguid, String attestationType,
                                     String attestationFormat, String transports, LocalDateTime cloneWarningAt) {
            this.id = id;
            this.deviceName = deviceName;
            this.rpId = rpId;
            this.status = status;
            this.lastUsedAt = lastUsedAt;
            this.createdAt = createdAt;
            this.backupEligible = backupEligible;
            this.backupState = backupState;
            this.cloneWarning = cloneWarning;
            this.aaguid = aaguid;
            this.attestationType = attestationType;
            this.attestationFormat = attestationFormat;
            this.transports = transports;
            this.cloneWarningAt = cloneWarningAt;
        }

        /**
         * 获取ID。
         *
         * @return 受影响行数
         */
        public Long getId() {
            return id;
        }

        /**
         * 获取设备名称。
         *
         * @return 字符串结果
         */
        public String getDeviceName() {
            return deviceName;
        }

        /**
         * 获取RPID。
         *
         * @return 字符串结果
         */
        public String getRpId() {
            return rpId;
        }

        /**
         * 获取状态。
         *
         * @return 字符串结果
         */
        public String getStatus() {
            return status;
        }

        /**
         * 获取最近Used时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getLastUsedAt() {
            return lastUsedAt;
        }

        /**
         * 获取Created时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        /**
         * 判断BackupEligible。
         *
         * @return 是否成功
         */
        public boolean isBackupEligible() {
            return backupEligible;
        }

        /**
         * 判断BackupState。
         *
         * @return 是否成功
         */
        public boolean isBackupState() {
            return backupState;
        }

        /**
         * 判断CloneWarning。
         *
         * @return 是否成功
         */
        public boolean isCloneWarning() {
            return cloneWarning;
        }

        /**
         * 获取Aaguid。
         *
         * @return 字符串结果
         */
        public String getAaguid() {
            return aaguid;
        }

        /**
         * 获取Attestation类型。
         *
         * @return 字符串结果
         */
        public String getAttestationType() {
            return attestationType;
        }

        /**
         * 获取AttestationFormat。
         *
         * @return 字符串结果
         */
        public String getAttestationFormat() {
            return attestationFormat;
        }

        /**
         * 获取Transports。
         *
         * @return 字符串结果
         */
        public String getTransports() {
            return transports;
        }

        /**
         * 获取CloneWarning时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getCloneWarningAt() {
            return cloneWarningAt;
        }
    }
}
