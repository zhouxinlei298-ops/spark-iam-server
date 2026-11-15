package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.DictMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPublicationTargetMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageCheckTaskMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadRecordMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 最新任务状态和当前配置版本都必须匹配，不能只相信旧result_json。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssManagementPrivateBucketGateTest {
    private static final String VERIFIED =
            "{\"status\":\"SUCCEEDED\",\"bucketExists\":true,\"privateBucketVerified\":true}";

    @Test
    void onlySucceededTaskAtRequestedRevisionCanPermitBinding() throws Exception {
        assertThat(repository("SUCCEEDED", VERIFIED).privateBucketVerified(1, 7)).isTrue();
    }

    @Test
    void pendingOrFailedTaskCannotReusePreviouslySucceededJson() throws Exception {
        assertThat(repository("PENDING", VERIFIED).privateBucketVerified(1, 7)).isFalse();
        assertThat(repository("FAILED", VERIFIED).privateBucketVerified(1, 7)).isFalse();
    }

    @Test
    void malformedOrNonPrivateResultFailsClosed() throws Exception {
        assertThat(repository("SUCCEEDED", "invalid").privateBucketVerified(1, 7)).isFalse();
        assertThat(
                repository(
                        "SUCCEEDED",
                        "{\"status\":\"SUCCEEDED\",\"bucketExists\":true,\"privateBucketVerified\":false}")
                        .privateBucketVerified(1, 7))
                .isFalse();
    }

    @Test
    void historicalReferenceSurvivesRemovalOfCurrentMounts() {
        OssConfigPublicationRepository publications = mock(OssConfigPublicationRepository.class);
        when(publications.findPublishedPayloads(eq("PUBLISHED"), anyLong(), anyInt()))
                .thenReturn(Collections.singletonList(publication(1, "{\"configs\":[{\"configId\":1}]}")));
        assertThat(repository("FAILED", null, publications).referenced(1)).isTrue();
        assertThat(repository("FAILED", null, publications).referenced(10)).isFalse();
    }

    @Test
    void corruptedHistoricalSnapshotRejectsChange() {
        OssConfigPublicationRepository publications = mock(OssConfigPublicationRepository.class);
        when(publications.findPublishedPayloads(eq("PUBLISHED"), anyLong(), anyInt()))
                .thenReturn(Collections.singletonList(publication(1, "invalid")));
        assertThatThrownBy(() -> repository("FAILED", null, publications).referenced(1))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("配置变更已拒绝");
    }

    @Test
    void historicalScanContinuesWithPrimaryKeyCursor() {
        OssConfigPublicationRepository publications = mock(OssConfigPublicationRepository.class);
        java.util.List<OssConfigPublication> first = new java.util.ArrayList<>();
        for (int id = 1; id <= 100; id++) {
            first.add(publication(id, "{\"configs\":[]}"));
        }
        when(publications.findPublishedPayloads("PUBLISHED", 0L, 100)).thenReturn(first);
        when(publications.findPublishedPayloads("PUBLISHED", 100L, 100))
                .thenReturn(Collections.singletonList(publication(101, "{\"configs\":[{\"configId\":\"9\"}]}")));
        assertThat(repository("FAILED", null, publications).referenced(9)).isTrue();
        verify(publications).findPublishedPayloads("PUBLISHED", 100L, 100);
    }

    @Test
    void invalidHistoricalShapeAndConfigIdRejectChange() {
        for (String payload : java.util.Arrays.asList("", "{}", "{\"configs\":[{}]}",
                "{\"configs\":[{\"configId\":1.5}]}", "{\"configs\":[],\"configs\":[]}")) {
            OssConfigPublicationRepository publications = mock(OssConfigPublicationRepository.class);
            when(publications.findPublishedPayloads(eq("PUBLISHED"), anyLong(), anyInt()))
                    .thenReturn(Collections.singletonList(publication(1, payload)));
            assertThatThrownBy(() -> repository("FAILED", null, publications).referenced(1))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    private OssConfigPublication publication(long id, String payload) {
        OssConfigPublication row = new OssConfigPublication();
        row.setId(id);
        row.setPayloadJson(payload);
        return row;
    }

    private OssManagementRepositoryAdapter repository(String status, String json) {
        return repository(status, json, mock(OssConfigPublicationRepository.class));
    }

    private OssManagementRepositoryAdapter repository(
            String status, String json, OssConfigPublicationRepository configPublicationRepository) {
        OssStorageConfigMapper mapper = mock(OssStorageConfigMapper.class);
        OssStorageCheckTaskMapper checkTaskMapper = mock(OssStorageCheckTaskMapper.class);
        DictMapper dictMapper = mock(DictMapper.class);
        OssPurposeBindingMapper purposeBindingMapper = mock(OssPurposeBindingMapper.class);
        OssPublicationTargetMapper publicationTargetMapper = mock(OssPublicationTargetMapper.class);
        OssPublicationConfigMapper publicationConfigMapper = mock(OssPublicationConfigMapper.class);
        OssUploadRecordMapper uploadRecordMapper = mock(OssUploadRecordMapper.class);
        OssUploadSessionMapper uploadSessionMapper = mock(OssUploadSessionMapper.class);
        OssStorageCheckTask task =
                new OssStorageCheckTask()
                        .setStatus(status)
                        .setResultJson("SUCCEEDED".equals(status) ? json : null);
        when(checkTaskMapper.findLatestBucketCheck(eq(1L), eq(7L), anyCollection()))
                .thenReturn(Collections.singletonList(task));
        return new OssManagementRepositoryAdapter(
                mapper,
                checkTaskMapper,
                dictMapper,
                purposeBindingMapper,
                publicationTargetMapper,
                publicationConfigMapper,
                configPublicationRepository,
                uploadRecordMapper,
                uploadSessionMapper);
    }
}
