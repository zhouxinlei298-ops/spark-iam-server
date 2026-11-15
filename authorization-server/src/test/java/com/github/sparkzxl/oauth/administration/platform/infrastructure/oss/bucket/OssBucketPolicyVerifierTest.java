package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 私有桶策略采用保守判定，条件式匿名授权也不能通过。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssBucketPolicyVerifierTest {
    @Test
    void absentPolicyAndExplicitIdentityAreAccepted() {
        assertThat(OssBucketPolicyVerifier.hasNoAnonymousAllow(null)).isTrue();
        assertThat(
                OssBucketPolicyVerifier.hasNoAnonymousAllow(
                        "{\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{\"AWS\":\"arn:aws:iam::123:user/file-service\"}}]}"))
                .isTrue();
    }

    @Test
    void anonymousAndNotPrincipalAreRejectedEvenWithConditions() {
        assertThat(
                OssBucketPolicyVerifier.hasNoAnonymousAllow(
                        "{\"Statement\":{\"Effect\":\"Allow\",\"Principal\":\"*\",\"Condition\":{\"IpAddress\":{\"aws:SourceIp\":\"127.0.0.1\"}}}}"))
                .isFalse();
        assertThat(
                OssBucketPolicyVerifier.hasNoAnonymousAllow(
                        "{\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":{\"AWS\":[\"trusted\",\"*\"]}}]}"))
                .isFalse();
        assertThat(
                OssBucketPolicyVerifier.hasNoAnonymousAllow(
                        "{\"Statement\":{\"Effect\":\"Allow\",\"NotPrincipal\":\"someone\"}}"))
                .isFalse();
    }

    @Test
    void malformedUnknownAndDuplicateFieldsAreRejected() {
        for (String policy :
                new String[]{
                        "invalid",
                        "{}",
                        "{\"Statement\":false}",
                        "{\"Statement\":{\"Effect\":\"Allow\"}}",
                        "{\"Statement\":[],\"Statement\":[]}"
                })
            assertThat(OssBucketPolicyVerifier.hasNoAnonymousAllow(policy)).isFalse();
    }
}
