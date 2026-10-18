package org.apollo.oauth.administration.authentication.application.port;

/** OAuth supplies application ownership; authentication consumes only the tenant identifier. */
public interface ApplicationTenantQueryPort {
    /** Returns the owning tenant, or null when the application does not exist. */
    String findTenantId(String appId);
}
