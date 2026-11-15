package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;

/**
 * 敏感操作步进专用 WebAuthn 凭据存储：全部读写走 {@code ForStepUp} Mapper 方法
 * （显式主体归属租户，不拼隐式工作租户条件），与登录 / 附加验证共享存储隔离。
 *
 * <p>注册（insert）与 userHandle 发现式查询不在步进仪式路径上，直接继承共享实现；
 * P5 契约测试限定 {@code ForStepUp} 方法只允许步进链路调用。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
public class StepUpWebAuthnCredentialStore extends ApolloWebAuthnCredentialStore {

    /**
     * 创建步进专用凭据存储。
     *
     * @param mapper Passkey Mapper
     * @param clock  应用时钟
     */
    public StepUpWebAuthnCredentialStore(PasskeyCredentialMapper mapper, java.time.Clock clock) {
        super(mapper, clock);
    }

    /**
     * {@inheritDoc}
     * <p>步进：按全局唯一 credential_id 查询（租户 / 状态由 WebAuthn 框架回校）。</p>
     */
    @Override
    public Optional<WebAuthnCredentialRecord> findByCredentialId(byte[] credentialId) {
        String id = encode(credentialId);
        return Optional.ofNullable(mapper.selectByCredentialIdForStepUp(id))
                .filter(entity -> "ACTIVE".equals(entity.getStatus()))
                .map(ApolloWebAuthnCredentialStore::toRecord);
    }

    /**
     * {@inheritDoc}
     * <p>步进：按显式主体归属租户查询 ACTIVE 凭据。</p>
     */
    @Override
    public List<WebAuthnCredentialRecord> findActiveByUser(TenantId tenantId, String userId) {
        Long id = parseLong(userId);
        if (id == null) {
            return Collections.emptyList();
        }
        return mapper.selectActiveByUserForStepUp(tenantId.value(), id)
                .stream().map(ApolloWebAuthnCredentialStore::toRecord).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     * <p>步进：按显式主体归属租户 + userHandle 查询最早创建的生效凭据。</p>
     */
    @Override
    public Optional<WebAuthnCredentialRecord> findByUserHandle(TenantId tenantId, byte[] userHandle) {
        if (userHandle == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(
                        mapper.selectFirstActiveByUserHandleForStepUp(tenantId.value(), encode(userHandle)))
                .map(ApolloWebAuthnCredentialStore::toRecord);
    }

    /**
     * {@inheritDoc}
     * <p>步进：按凭据归属租户回写认证状态，命中 0 行视为并发状态迁移失败（与共享语义一致）。</p>
     */
    @Override
    public void updateAuthenticationState(com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state) {
        int updated = mapper.updateAuthenticationStateForStepUp(state.tenantId(), encode(state.credentialId()),
                state.signCount(), state.backupState(), now());
        if (updated != 1) {
            throw new com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException(
                    com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.CREDENTIAL_STATE_TRANSITION_INVALID,
                    "credential is no longer active or authentication state changed");
        }
    }
}
