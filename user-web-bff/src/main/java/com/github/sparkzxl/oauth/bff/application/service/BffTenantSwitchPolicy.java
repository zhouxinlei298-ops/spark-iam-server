package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.security.ManagementTenantAccessPolicy;

/**
 * BFF租户切换策略。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-07 11:37:03
 */
final class BffTenantSwitchPolicy {

    boolean canSwitchTenant(BffSession session) {
        return denialReason(session) == null;
    }

    BffTenantSwitchDenialReason denialReason(BffSession session) {
        AuthenticatedIdentity identity = session.identity();
        ManagementTenantAccessPolicy.DenialReason reason =
                ManagementTenantAccessPolicy.denialReason(
                        session.registrationId(),
                        identity.principal().tenantId(),
                        identity.claims() == null ? null : identity.claims().get("userType"));
        return reason == null ? null : BffTenantSwitchDenialReason.valueOf(reason.name());
    }
}
