package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssUploadTransferGateway;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssUploadTransferGateway.UploadTicket;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 初始化失败后是否释放供应商 multipart 会话的判定测试。
 *
 * <p>只有「已选出策略 + 已返回票据 + 多分片」才说明供应商侧存在会话，
 * 单分片占位与创建前失败都不应触发 abort。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-13
 */
class ManagedOssFileStorageInitializationCleanupTest {

    /**
     * 多分片且已返回票据：需要释放。
     */
    @Test
    void releasesProviderSessionForMultipartInitialization() {
        OssUploadTransferGateway gateway = mock(OssUploadTransferGateway.class);
        UploadTicket ticket = new UploadTicket("upload-1", Collections.emptyList());
        assertThat(ManagedOssFileStorage.shouldAbortProviderSession(gateway, ticket, 3)).isTrue();
    }

    /**
     * 单分片没有供应商 multipart 会话（relay 用占位标识）：不释放。
     */
    @Test
    void skipsSinglePartSessions() {
        OssUploadTransferGateway gateway = mock(OssUploadTransferGateway.class);
        UploadTicket ticket = new UploadTicket("placeholder", Collections.emptyList());
        assertThat(ManagedOssFileStorage.shouldAbortProviderSession(gateway, ticket, 1)).isFalse();
    }

    /**
     * 会话创建前失败（无策略或无票据）：不释放。
     */
    @Test
    void skipsWhenSessionWasNeverCreated() {
        assertThat(ManagedOssFileStorage.shouldAbortProviderSession(null, null, 3)).isFalse();
        OssUploadTransferGateway gateway = mock(OssUploadTransferGateway.class);
        assertThat(ManagedOssFileStorage.shouldAbortProviderSession(gateway, null, 3)).isFalse();
        assertThat(ManagedOssFileStorage.shouldAbortProviderSession(
                gateway, new UploadTicket(null, Collections.emptyList()), 3)).isFalse();
    }
}
