package com.github.sparkzxl.oauth.bff.application.service;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;

/**
 * BFF回调失败。
 *
 * @author zhouxinlei
 * @since 2026-09-09
 */
enum BffCallbackFailure {

    CALLBACK_INVALID("callback_invalid", OAuth2ErrorCodes.INVALID_REQUEST,
            "BFF callback was rejected because its state is invalid"),
    CLIENT_CONFIGURATION_FAILED("client_configuration_failed", OAuth2ErrorCodes.INVALID_CLIENT,
            "BFF client authentication failed"),
    AUTHORIZATION_DENIED("authorization_denied", OAuth2ErrorCodes.ACCESS_DENIED,
            "Authorization server denied the BFF authorization request"),
    AUTHENTICATION_UNAVAILABLE("authentication_unavailable", OAuth2ErrorCodes.SERVICE_UNAVAILABLE,
            "Authorization service is unavailable"),
    AUTHENTICATION_FAILED("authentication_failed", OAuth2ErrorCodes.SERVER_ERROR,
            "BFF OIDC callback failed");

    private final String publicError;
    private final String observabilityError;
    private final String description;

    BffCallbackFailure(String publicError, String observabilityError, String description) {
        this.publicError = publicError;
        this.observabilityError = observabilityError;
        this.description = description;
    }

    static BffCallbackFailure fromOAuthError(String error) {
        if (OAuth2ErrorCodes.INVALID_CLIENT.equals(error)) {
            return CLIENT_CONFIGURATION_FAILED;
        }
        if (OAuth2ErrorCodes.ACCESS_DENIED.equals(error)) {
            return AUTHORIZATION_DENIED;
        }
        if (OAuth2ErrorCodes.SERVER_ERROR.equals(error)
                || OAuth2ErrorCodes.SERVICE_UNAVAILABLE.equals(error)
                || OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE.equals(error)) {
            return AUTHENTICATION_UNAVAILABLE;
        }
        return AUTHENTICATION_FAILED;
    }

    String publicError() {
        return publicError;
    }

    String observabilityError() {
        return observabilityError;
    }

    String description() {
        return description;
    }
}
