package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.access;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 附件短期访问票据签名器测试：往返一致、过期拒绝、篡改与跨附件拒绝。
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
class OssAttachmentAccessTicketSignerTest {

    private static final long FUTURE = System.currentTimeMillis() + 120_000L;

    /**
     * 签名往返一致且格式为 Base64URL 无 padding。
     */
    @Test
    void signThenVerifyMatches() {
        String signature = OssAttachmentAccessTicketSigner.sign(9L, FUTURE);
        assertThat(OssAttachmentAccessTicketSigner.verify(9L, FUTURE, signature)).isTrue();
        assertThat(signature).doesNotContain("=").doesNotContain("+").doesNotContain("/");
        assertThat(OssAttachmentAccessTicketSigner.sign(9L, FUTURE)).isEqualTo(signature);
    }

    /**
     * 过期票据拒绝。
     */
    @Test
    void expiredTicketIsRejected() {
        long past = System.currentTimeMillis() - 1_000L;
        String signature = OssAttachmentAccessTicketSigner.sign(9L, past);
        assertThat(OssAttachmentAccessTicketSigner.verify(9L, past, signature)).isFalse();
    }

    /**
     * 篡改附件 ID、expires 与非法签名拒绝。
     */
    @Test
    void mismatchedInputsAreRejected() {
        String signature = OssAttachmentAccessTicketSigner.sign(9L, FUTURE);
        assertThat(OssAttachmentAccessTicketSigner.verify(10L, FUTURE, signature)).isFalse();
        assertThat(OssAttachmentAccessTicketSigner.verify(9L, FUTURE + 1, signature)).isFalse();
        assertThat(OssAttachmentAccessTicketSigner.verify(9L, FUTURE, null)).isFalse();
        assertThat(OssAttachmentAccessTicketSigner.verify(9L, FUTURE, "bad-ticket!!")).isFalse();
    }

    /**
     * 默认票据有效期在 5 分钟量级。
     */
    @Test
    void defaultExpiryIsShortLived() {
        long now = System.currentTimeMillis();
        assertThat(OssAttachmentAccessTicketSigner.defaultExpiresAt())
                .isBetween(now + 290_000L, now + 310_000L);
    }
}
