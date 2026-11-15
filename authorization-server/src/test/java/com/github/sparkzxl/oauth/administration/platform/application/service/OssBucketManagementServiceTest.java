package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.application.port.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 桶管理请求固定配置及版本，不接受任意位置。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssBucketManagementServiceTest {
    private final OssPlatformManagementAccess access = mock(OssPlatformManagementAccess.class);
    private final OssManagementRepository configurations = mock(OssManagementRepository.class);
    private final OssBucketCheckQueue checks = mock(OssBucketCheckQueue.class);
    private final OssBucketManagementService service =
            new OssBucketManagementService(access, configurations, checks);

    @Test
    void deniedRequestDoesNotAccessConfiguration() {
        when(access.requiredActor()).thenThrow(new SecurityException());
        assertThatThrownBy(() -> service.request(1, 1, "VERIFY_BUCKET"))
                .isInstanceOf(SecurityException.class);
        verifyNoInteractions(configurations, checks);
    }

    @Test
    void mismatchedRevisionAndInvalidOperationNeverEnqueue() {
        when(access.requiredActor()).thenReturn("actor");
        when(configurations.claimVersion(1)).thenReturn(OssStorageDefinition.builder().revision(3).build());
        assertThatThrownBy(() -> service.request(1, 2, "VERIFY_BUCKET"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.request(1, 3, "SET_PUBLIC_POLICY"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(checks);
    }

    @Test
    void retiredConfigurationCannotCreateButMayVerifyExistingBucket() {
        when(access.requiredActor()).thenReturn("actor");
        OssStorageDefinition definition =
                OssStorageDefinition.builder().revision(3).retired(true).build();
        when(configurations.claimVersion(1)).thenReturn(definition);
        assertThatThrownBy(() -> service.request(1, 3, "CREATE_BUCKET"))
                .isInstanceOf(IllegalArgumentException.class);
        service.request(1, 3, "VERIFY_BUCKET");
        verify(checks).enqueue(definition, "VERIFY_BUCKET", "actor");
    }
}
