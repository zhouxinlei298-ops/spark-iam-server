package com.github.sparkzxl.oauth.iam.authorization.application.model;

import com.github.sparkzxl.iam.webauthn.WebAuthnRegistrationProof;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * Passkey注册命令对象。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@Getter
@RequiredArgsConstructor
@Accessors(fluent = true)
public final class PasskeyRegistrationCommand {

    @NonNull
    private final String deviceName;
    @NonNull
    private final WebAuthnRegistrationProof proof;
}
