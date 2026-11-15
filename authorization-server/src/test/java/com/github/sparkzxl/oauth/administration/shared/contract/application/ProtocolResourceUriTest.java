package com.github.sparkzxl.oauth.administration.shared.contract.application;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/** 资源标识必须绝对、无凭据、无 fragment，并在写入前规范化。 */
class ProtocolResourceUriTest {
    @Test
    void normalizesSchemeHostDefaultPortAndDotSegments() {
        assertThat(ProtocolResourceUri.normalize("HTTPS://API.Example.com:443/a/../orders"))
                .isEqualTo("https://api.example.com/orders");
        assertThat(ProtocolResourceUri.normalize("urn:example:orders")).isEqualTo("urn:example:orders");
    }
    @Test
    void rejectsRelativeFragmentCredentialsBlankAndMalformedValues() {
        for (String value : new String[]{null, "", "/orders", "https://api.example.com/#x",
                "https://user:password@api.example.com/orders", "https://", "https:orders", "https://a b/orders"}) {
            assertThatThrownBy(() -> ProtocolResourceUri.normalize(value)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
