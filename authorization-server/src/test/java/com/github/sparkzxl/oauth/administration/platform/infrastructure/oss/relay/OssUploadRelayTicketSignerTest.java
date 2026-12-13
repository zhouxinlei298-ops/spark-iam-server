package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 接片票据签名器测试：往返一致、过期拒绝、跨片与篡改拒绝、常量输出形态。
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
class OssUploadRelayTicketSignerTest {

    /** 32 位十六进制会话标识样例。 */
    private static final String SESSION = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static final long FUTURE = System.currentTimeMillis() + 60_000L;

    /**
     * 签名往返一致。
     */
    @Test
    void signThenVerifyMatches() {
        String signature = OssUploadRelayTicketSigner.sign(SESSION, 3, FUTURE);
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 3, FUTURE, signature)).isTrue();
    }

    /**
     * 过期票据拒绝。
     */
    @Test
    void expiredTicketIsRejected() {
        long past = System.currentTimeMillis() - 1_000L;
        String signature = OssUploadRelayTicketSigner.sign(SESSION, 1, past);
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 1, past, signature)).isFalse();
    }

    /**
     * 跨片串用、会话替换与参数篡改拒绝。
     */
    @Test
    void mismatchedInputsAreRejected() {
        String signature = OssUploadRelayTicketSigner.sign(SESSION, 2, FUTURE);
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 3, FUTURE, signature)).isFalse();
        assertThat(OssUploadRelayTicketSigner.verify("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", 2, FUTURE, signature)).isFalse();
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 2, FUTURE + 1, signature)).isFalse();
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 2, FUTURE, null)).isFalse();
        assertThat(OssUploadRelayTicketSigner.verify(SESSION, 2, FUTURE, "not-base64!!")).isFalse();
    }

    /**
     * 同参数重复签名稳定；签名格式为 Base64URL 无 padding。
     */
    @Test
    void signatureIsDeterministicAndUrlSafe() {
        String first = OssUploadRelayTicketSigner.sign(SESSION, 1, FUTURE);
        String second = OssUploadRelayTicketSigner.sign(SESSION, 1, FUTURE);
        assertThat(first).isEqualTo(second);
        assertThat(first).doesNotContain("=").doesNotContain("+").doesNotContain("/");
    }
}
