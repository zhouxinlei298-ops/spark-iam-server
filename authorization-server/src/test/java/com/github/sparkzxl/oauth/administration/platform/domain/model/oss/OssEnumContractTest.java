package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * OSS枚举的历史编码兼容及未知操作拒绝契约。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssEnumContractTest {
    @Test
    void descriptionsAreReadableAndCodesStillRoundTrip() throws ReflectiveOperationException {
        Class<?>[] contracts = {
                OssAttachmentLocationStatusEnum.class,
                OssBindingScopeEnum.class,
                OssErrorCodeEnum.class,
                OssPublicationTaskStatusEnum.class,
                OssServiceAccountCapabilityEnum.class,
                OssStorageCapabilityEnum.class,
                OssStorageCheckOperationEnum.class,
                OssStorageCheckStatusEnum.class,
                OssTenantScopeEnum.class,
                OssUploadCleanupStatusEnum.class,
                OssUploadModeEnum.class,
                OssUploadSessionStatusEnum.class,
        };
        for (Class<?> contract : contracts) {
            for (Object value : contract.getEnumConstants()) {
                String description = (String) contract.getMethod("getDescription").invoke(value);
                String code = (String) contract.getMethod("getCode").invoke(value);
                assertThat(description).isNotBlank().containsPattern("[\\u4e00-\\u9fff]");
                assertThat(contract.getMethod("fromCode", String.class).invoke(null, code))
                        .isSameAs(value);
            }
        }
        assertThat(OssUploadSessionStatusEnum.FAILED.getDescription()).isEqualTo("上传失败");
        assertThat(OssUploadCleanupStatusEnum.FAILED.getDescription()).isEqualTo("清理失败");
        assertThat(OssStorageCheckStatusEnum.FAILED.getDescription()).isEqualTo("桶检查失败");
        assertThat(OssPublicationTaskStatusEnum.FAILED.getDescription()).isEqualTo("发布失败");
    }

    @Test
    void taskAndCleanupFailuresRemainSeparateContractsWithSameHistoricalCode() {
        assertThat(OssUploadSessionStatusEnum.FAILED.getCode()).isEqualTo("FAILED");
        assertThat(OssUploadCleanupStatusEnum.FAILED.getCode()).isEqualTo("FAILED");
        assertThat(OssStorageCheckStatusEnum.SUCCEEDED.getCode()).isEqualTo("SUCCEEDED");
        assertThat(OssPublicationTaskStatusEnum.PUBLISHED.getCode()).isEqualTo("PUBLISHED");
        for (OssUploadSessionStatusEnum state : OssUploadSessionStatusEnum.values()) {
            assertThat(OssUploadSessionStatusEnum.fromCode(state.getCode())).isSameAs(state);
        }
    }

    @Test
    void rejectsMissingOrUnregisteredOperations() {
        for (String code :
                new String[]{null, "", "create_bucket", "REMOVE_BUCKET", " CREATE_BUCKET"}) {
            assertThatThrownBy(() -> OssStorageCheckOperationEnum.fromCode(code))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(OssStorageCheckOperationEnum.fromCode("VERIFY_BUCKET"))
                .isSameAs(OssStorageCheckOperationEnum.VERIFY_BUCKET);
    }
}
