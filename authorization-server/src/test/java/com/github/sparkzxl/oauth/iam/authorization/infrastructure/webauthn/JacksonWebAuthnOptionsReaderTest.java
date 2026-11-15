package com.github.sparkzxl.oauth.iam.authorization.infrastructure.webauthn;

import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * JacksonWeb认证选项Reader测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class JacksonWebAuthnOptionsReaderTest {

    private final JacksonWebAuthnOptionsReader reader = new JacksonWebAuthnOptionsReader();

    @Test
    void parsesNestedWebAuthnOptions() {
        Map<String, Object> options = reader.read(
                "{\"challenge\":\"AQID\",\"rp\":{\"id\":\"login.example.com\"},\"pubKeyCredParams\":[]}");

        assertThat(options).containsEntry("challenge", "AQID");
        assertThat(options.get("rp")).isInstanceOf(Map.class);
    }

    @Test
    void unwrapsCredentialsCreateJsonPublicKeyEnvelope() {
        Map<String, Object> options = reader.read(
                "{\"publicKey\":{\"challenge\":\"AQID\",\"rp\":{\"id\":\"login.example.com\"},"
                        + "\"pubKeyCredParams\":[]}}");

        assertThat(options).containsEntry("challenge", "AQID");
        assertThat(options).doesNotContainKey("publicKey");
        assertThat(options.get("rp")).isInstanceOf(Map.class);
    }

    @Test
    void rejectsMissingOrMalformedOptionsWithoutLeakingContent() {
        assertThatIllegalStateException().isThrownBy(() -> reader.read(null))
                .withMessage("WebAuthn options are missing");
        assertThatIllegalStateException().isThrownBy(() -> reader.read("  "))
                .withMessage("WebAuthn options are missing");
        assertThatIllegalStateException().isThrownBy(() -> reader.read("{not-json"))
                .withMessage("WebAuthn options are invalid");
    }
}
