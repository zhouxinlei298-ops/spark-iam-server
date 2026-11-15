package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 含密码请求比较的完整输入、字段边界与算法失败关闭验证。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
class PublicAccountRequestVerifierTest {
    /** 超过 BCrypt 72 字节边界的差异也必须影响比较结果。 */
    @Test
    void comparesCompletePasswordAndBindings() {
        String prefix = new String(new char[90]).replace('\0', 'a');
        List<String> request = Arrays.asList("tenant-test", "registration", "flow-test", prefix + "A");
        byte[] salt = PublicAccountRequestVerifier.newSalt();
        byte[] verifier = PublicAccountRequestVerifier.derive(request, salt);
        assertThat(PublicAccountRequestVerifier.matches(PublicAccountRequestVerifier.VERSION, request, salt, verifier)).isTrue();
        assertThat(PublicAccountRequestVerifier.matches(PublicAccountRequestVerifier.VERSION,
                Arrays.asList("tenant-test", "registration", "flow-test", prefix + "B"), salt, verifier)).isFalse();
        assertThat(PublicAccountRequestVerifier.matches(PublicAccountRequestVerifier.VERSION,
                Arrays.asList("other-tenant", "registration", "flow-test", prefix + "A"), salt, verifier)).isFalse();
    }

    /** 长度前缀区分拼接后相同的字段，不同盐不会产生相同验证器。 */
    @Test
    void separatesFieldBoundariesAndSalts() {
        byte[] salt = PublicAccountRequestVerifier.newSalt();
        byte[] verifier = PublicAccountRequestVerifier.derive(Arrays.asList("ab", "c"), salt);
        assertThat(PublicAccountRequestVerifier.matches(PublicAccountRequestVerifier.VERSION,
                Arrays.asList("a", "bc"), salt, verifier)).isFalse();
        assertThat(PublicAccountRequestVerifier.matches(PublicAccountRequestVerifier.VERSION,
                Arrays.asList("ab", "c"), PublicAccountRequestVerifier.newSalt(), verifier)).isFalse();
        assertThat(PublicAccountRequestVerifier.matches("unknown", Arrays.asList("ab", "c"), salt, verifier)).isFalse();
    }

    /** 非法盐与字段在昂贵计算前拒绝，不回退快速摘要。 */
    @Test
    void rejectsInvalidInputs() {
        assertThatThrownBy(() -> PublicAccountRequestVerifier.derive(Arrays.asList("x"), new byte[16]))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PublicAccountRequestVerifier.derive(Arrays.asList((String) null),
                PublicAccountRequestVerifier.newSalt())).isInstanceOf(IllegalArgumentException.class);
    }
}
