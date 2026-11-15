package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.iam.core.user.CredentialGenerationLookup;
import com.github.sparkzxl.iam.core.user.CredentialGenerationValidator;
import java.util.Objects;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 严格在线世代模式下的撤销确认适配。
 * Validator 未装配时不可用；确认权威世代已达到原固定目标后才允许待办完成。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Primary
@Component
public class OnlineGenerationPublicPasswordResetCredentialRevoker implements PublicPasswordResetCredentialRevoker {
    private final CredentialGenerationLookup generations;
    private final ObjectProvider<CredentialGenerationValidator> validators;

    /**
     * 注入权威世代读取和可选严格校验器；二者均不提供缓存或故障放行。
     *
     * @param generations 宿主权威在线查询
     * @param validators 严格模式 Validator 提供方
     */
    public OnlineGenerationPublicPasswordResetCredentialRevoker(CredentialGenerationLookup generations,
            ObjectProvider<CredentialGenerationValidator> validators) {
        this.generations = Objects.requireNonNull(generations, "generations");
        this.validators = Objects.requireNonNull(validators, "validators");
    }

    /** {@inheritDoc} */
    @Override
    public boolean available() {
        return validators.getIfAvailable() != null;
    }

    /** {@inheritDoc} */
    @Override
    public void revoke(String tenantId, String flowId, Long subjectId, long credentialGeneration, long claimVersion) {
        if (!available()) {
            throw new IllegalStateException("online credential generation mode is not enabled");
        }
        if (tenantId == null || tenantId.isEmpty() || subjectId == null || subjectId <= 0
                || credentialGeneration <= 1) {
            throw new IllegalArgumentException("invalid online generation revocation target");
        }
        long current = generations.currentGeneration(tenantId, String.valueOf(subjectId));
        if (current < credentialGeneration) {
            throw new IllegalStateException("credential generation has not reached the fixed target");
        }
    }
}
