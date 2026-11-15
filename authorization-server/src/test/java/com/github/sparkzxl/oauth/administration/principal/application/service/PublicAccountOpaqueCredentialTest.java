package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * opaque 凭证规范编码与拒绝边界，不将随机秘密作为断言失败输出。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
class PublicAccountOpaqueCredentialTest {
    /** 生成值具有固定长度、规范编码与不同摘要；随机性本身仍由 JCA 保证。 */
    @Test
    void generatedCredentialsAreCanonicalAndDistinct() {
        Set<String> digests = new HashSet<>();
        for (int count = 0; count < 1000; count++) {
            String credential = PublicAccountOpaqueCredential.generate();
            assertThat(credential.length()).isEqualTo(43);
            assertThat(PublicAccountOpaqueCredential.digest(credential).isPresent()).isTrue();
            digests.add(PublicAccountOpaqueCredential.digest(credential).get());
        }
        assertThat(digests.size()).isEqualTo(1000);
    }

    /** 同字节的非规范末位、填充、空白、签名格式及异常长度均拒绝。 */
    @Test
    void rejectsMalformedAndNonCanonicalCredentials() {
        String canonical = new String(new char[43]).replace('\0', 'A');
        assertThat(PublicAccountOpaqueCredential.digest(canonical).isPresent()).isTrue();
        for (String invalid : new String[]{null, "", canonical + "=", " " + canonical,
                canonical.substring(0, 42) + "B", canonical.substring(0, 42) + "+", "v1.payload.mac"}) {
            assertThat(PublicAccountOpaqueCredential.digest(invalid).isPresent()).isFalse();
        }
    }
}
