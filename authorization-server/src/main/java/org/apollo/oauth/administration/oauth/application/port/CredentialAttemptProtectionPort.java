package org.apollo.oauth.administration.oauth.application.port;

/** Credential protection capability consumed by principal; failures remain fail-closed. */
public interface CredentialAttemptProtectionPort {
    AttemptProtection resolve(String tenantId, String appId, String credentialIdentifier);

    interface AttemptProtection {
        boolean isLocked();
        void recordFailure();
        void recordSuccess();
    }
}
