package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.authorization.application.model.TotpEnrollmentQrMaterial;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloTotpEnrollmentQrGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * ApolloTOTP登记QrGenerator测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloTotpEnrollmentQrGeneratorTest {

    @Test
    void generatesStandardTotpOtpAuthUriInsteadOfExternalQrImageUrl() {
        TotpEnrollmentQrMaterial material = new ApolloTotpEnrollmentQrGenerator().generate("alice@example.com");
        URI uri = URI.create(material.otpAuthUri());
        Map<String, String> parameters = queryParameters(uri);

        assertEquals("otpauth", uri.getScheme());
        assertEquals("totp", uri.getHost());
        assertEquals("/AuthCloud:alice@example.com", uri.getPath());
        assertEquals(material.secret(), parameters.get("secret"));
        assertEquals("AuthCloud", parameters.get("issuer"));
        assertEquals("SHA1", parameters.get("algorithm"));
        assertEquals("6", parameters.get("digits"));
        assertEquals("30", parameters.get("period"));
        assertFalse(material.otpAuthUri().contains("api.qrserver.com"));
    }

    private Map<String, String> queryParameters(URI uri) {
        Map<String, String> parameters = new LinkedHashMap<>();
        for (String parameter : uri.getQuery().split("&")) {
            String[] pair = parameter.split("=", 2);
            parameters.put(pair[0], pair.length == 2 ? pair[1] : "");
        }
        return parameters;
    }
}
