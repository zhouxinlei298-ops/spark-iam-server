package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.oss.context.FileUploadContext;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRecordVO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * 文件Chunk服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@ExtendWith(MockitoExtension.class)
class FileChunkServiceImplTest {

    @Mock
    private OssUploadRecordRepository ossUploadRecordRepository;
    @Mock
    private FileUploadContext fileUploadContext;
    @Mock
    private RedisOps redisOps;

    @Test
    void uploadPartBindsDtoToRelayPort() {
        com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPartRelayPort relay =
                mock(
                        com.github.sparkzxl.oauth.administration.platform.application.port.oss
                                .OssPartRelayPort.class);
        // 供应商客户端会真实消费字节流后再返回 ETag。
        org.mockito.Mockito.doAnswer(
                        call -> {
                            java.io.InputStream body = call.getArgument(4);
                            byte[] buffer = new byte[8192];
                            while (body.read(buffer) > 0) {
                                // 消费完整分片
                            }
                            return "etag-part";
                        })
                .when(relay)
                .uploadPart(
                        org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyInt(),
                        org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyString(),
                        any(java.io.InputStream.class),
                        org.mockito.ArgumentMatchers.anyLong());
        org.springframework.beans.factory.ObjectProvider<
                        com.github.sparkzxl.oauth.administration.platform.application.port.oss
                                .OssPartRelayPort>
                provider = mock(org.springframework.beans.factory.ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(relay);
        FileChunkServiceImpl service =
                new FileChunkServiceImpl(
                        ossUploadRecordRepository,
                        mock(org.springframework.beans.factory.ObjectProvider.class),
                        provider,
                        mock(
                                com.github.sparkzxl.oauth.administration.shared.application.port
                                        .AuthenticatedUserContext.class));
        com.github.sparkzxl.oauth.administration.platform.application.model.UploadPartDTO request =
                new com.github.sparkzxl.oauth.administration.platform.application.model.UploadPartDTO()
                        .setSession("0123456789abcdef0123456789abcdef")
                        .setPart(2)
                        .setExpires(1797065000000L)
                        .setSig("signature");
        byte[] payload = new byte[64];
        String etag =
                service.uploadPart(
                        request, new java.io.ByteArrayInputStream(payload), payload.length);
        assertEquals("etag-part", etag);
        verify(relay, times(1))
                .uploadPart(
                        org.mockito.ArgumentMatchers.eq("0123456789abcdef0123456789abcdef"),
                        org.mockito.ArgumentMatchers.eq(2),
                        org.mockito.ArgumentMatchers.eq(1797065000000L),
                        org.mockito.ArgumentMatchers.eq("signature"),
                        any(java.io.InputStream.class),
                        org.mockito.ArgumentMatchers.eq(64L));
    }

    @Test
    void mapsPersistenceRecordsToStableViews() {
        OssUploadRecord record =
                new OssUploadRecord()
                        .setId(7L)
                        .setMd5("md5")
                        .setOriginalFileName("report.pdf")
                        .setObjectName("2026/report.pdf")
                        .setFullPath("https://files.example/report.pdf")
                        .setSize(128L)
                        .setTenantId("tenant-a");
        when(ossUploadRecordRepository.list(
                org.mockito.ArgumentMatchers.any(
                        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper
                                .class)))
                .thenReturn(Collections.singletonList(record));
        com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext identity =
                org.mockito.Mockito.mock(
                        com.github.sparkzxl.oauth.administration.shared.application.port
                                .AuthenticatedUserContext.class);
        when(identity.requiredTenantId()).thenReturn("tenant-a");
        when(identity.requiredSubject()).thenReturn("7");
        FileChunkServiceImpl service =
                new FileChunkServiceImpl(
                        ossUploadRecordRepository,
                        org.mockito.Mockito.mock(
                                org.springframework.beans.factory.ObjectProvider.class),
                        org.mockito.Mockito.mock(
                                org.springframework.beans.factory.ObjectProvider.class),
                        identity);

        List<OssUploadRecordVO> result = service.getFileList();

        assertEquals(1, result.size());
        assertEquals(Long.valueOf(7L), result.get(0).getId());
        assertEquals("report.pdf", result.get(0).getOriginalFileName());
        assertEquals("tenant-a", result.get(0).getTenantId());
        verify(ossUploadRecordRepository, times(1))
                .list(
                        org.mockito.ArgumentMatchers.any(
                                com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper
                                        .class));
    }
}
