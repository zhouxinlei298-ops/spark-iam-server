package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationDocument;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPurposeBinding;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 绑定切换与禁用后历史读取目标保留、位置冻结和凭据边界测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class DatabaseOssPublicationSnapshotBuilderTest {

    private final OssStorageConfigMapper configs = mock(OssStorageConfigMapper.class);

    private final OssPurposeBindingMapper bindings = mock(OssPurposeBindingMapper.class);

    private final DatabaseOssPublicationSnapshotBuilder builder =
            new DatabaseOssPublicationSnapshotBuilder(configs, bindings);

    private final OssPublicationTargetDefinition target =
            new OssPublicationTargetDefinition("ns", "group", "test")
                    .withScope(
                            new OssPublicationScope(
                                    2,
                                    "apollo-file",
                                    "ALL",
                                    Collections.emptyList(),
                                    Arrays.asList(1L, 2L)));

    @Test
    void bindingSwitchRetainsOriginalAuthorizedTargetForHistoricalRead() {
        OssStorageConfig first = config(1);
        OssStorageConfig second = config(2);
        OssPurposeBinding binding = binding(1);
        when(configs.selectList(null)).thenReturn(Arrays.asList(first, second));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding));
        OssPublicationDocument initial = builder.build(target, 1, null);
        binding.setConfigId(2L).setRevision(2L);
        OssPublicationDocument next = builder.build(target, 2, initial.getPayload());
        OssRuntimeSnapshot snapshot =
                new OssSnapshotCodec().decode(next.getPayload(), "test", Instant.now());
        assertThat(snapshot.getTargets()).hasSize(2);
        assertThat(next.getPayload())
                .contains("sealed:0123456789abcdef0123456789abcdef")
                .doesNotContain("accessKey", "secretKey");
    }

    @Test
    void initiallyDisabledBindingDoesNotAuthorizeConfiguration() {
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config(1)));
        when(bindings.selectList(null))
                .thenReturn(Collections.singletonList(binding(1).setEnabled(0)));
        OssPublicationDocument document = builder.build(target, 1, null);
        OssRuntimeSnapshot snapshot =
                new OssSnapshotCodec().decode(document.getPayload(), "test", Instant.now());
        assertThat(snapshot.getTargets()).isEmpty();
        assertThatThrownBy(
                () -> snapshot.boundTarget("apollo-file", "tenant", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void disablingPreviouslyEnabledBindingRetainsOnlyHistoricalAuthorization() {
        OssPurposeBinding binding = binding(1);
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config(1)));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding));
        String previous = builder.build(target, 1, null).getPayload();
        binding.setEnabled(0).setRevision(2L);
        OssPurposeBinding other = binding(1).setServiceCode("apollo-dataflow").setEnabled(0);
        when(bindings.selectList(null)).thenReturn(Arrays.asList(binding, other));
        String document = builder.build(target, 2, previous).getPayload();
        OssRuntimeSnapshot snapshot =
                new OssSnapshotCodec().decode(document, "test", Instant.now());
        assertThat(snapshot.getTargets()).hasSize(1);
        assertThat(snapshot.getTargets().iterator().next().getAuthorizedServices())
                .containsExactly("apollo-file");
        assertThatThrownBy(
                () -> snapshot.boundTarget("apollo-file", "tenant", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void publishedLocationCannotChangeOrDisappear() {
        OssStorageConfig config = config(1);
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(1)));
        String previous = builder.build(target, 1, null).getPayload();
        config.setBucketName("another-bucket");
        assertThatThrownBy(() -> builder.build(target, 2, previous))
                .isInstanceOf(IllegalStateException.class);
        when(configs.selectList(null)).thenReturn(Collections.emptyList());
        assertThatThrownBy(() -> builder.build(target, 2, previous))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void mismatchedPurposeOrUntrustedSecretReferenceRejectsWholeSnapshot() {
        OssStorageConfig config = config(1).setSecretRef("/tmp/key");
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(1)));
        assertThatThrownBy(() -> builder.build(target, 1, null))
                .isInstanceOf(IllegalStateException.class);
        config.setSecretRef("sealed:0123456789abcdef0123456789abcdef").setPurpose("PUBLIC_ASSET");
        assertThatThrownBy(() -> builder.build(target, 1, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void credentialRotationRequiresNewRevisionAndKeepsOriginalLocation() {
        OssStorageConfig config = config(1);
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(1)));
        String initial = builder.build(target, 1, null).getPayload();
        config.setSecretRef("sealed:fedcba9876543210fedcba9876543210");
        assertThatThrownBy(() -> builder.build(target, 2, initial))
                .isInstanceOf(IllegalStateException.class);
        config.setRevision(2L);
        String rotated = builder.build(target, 2, initial).getPayload();
        assertThat(rotated).contains("sealed:fedcba9876543210fedcba9876543210").contains("test-bucket");
    }

    @Test
    void selectedScopeClipsOtherServicesTenantsAndUnmountedConfigs() {
        OssPublicationTargetDefinition selected =
                new OssPublicationTargetDefinition(
                        "ns", "group", "apollo-oss-config-file.yaml", "test")
                        .withScope(
                                new OssPublicationScope(
                                        2,
                                        "apollo-file",
                                        "SELECTED",
                                        Collections.singletonList("tenant-a"),
                                        Collections.singletonList(1L)));
        when(configs.selectList(null)).thenReturn(Arrays.asList(config(1), config(2)));
        when(bindings.selectList(null))
                .thenReturn(
                        Arrays.asList(
                                binding(1),
                                binding(2),
                                binding(1).setServiceCode("apollo-dataflow"),
                                binding(1).setScopeType("TENANT").setScopeId("tenant-b")));
        OssRuntimeSnapshot snapshot =
                new OssSnapshotCodec()
                        .decode(
                                builder.build(selected, 1, null).getPayload(),
                                "test",
                                Instant.now());
        assertThat(snapshot.getTargets()).hasSize(1);
        assertThat(
                snapshot.boundTarget("apollo-file", "tenant-a", "BUSINESS_ATTACHMENT")
                        .getConfigId())
                .isEqualTo("1");
        assertThatThrownBy(
                () ->
                        snapshot.boundTarget(
                                "apollo-file", "tenant-b", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(
                () ->
                        snapshot.boundTarget(
                                "apollo-dataflow", "tenant-a", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unmountRevokesPreviouslyPublishedHistoricalConfig() {
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config(1)));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(1)));
        String previous = builder.build(target, 1, null).getPayload();
        OssPublicationTargetDefinition revoked =
                new OssPublicationTargetDefinition("ns", "group", "test")
                        .withScope(
                                new OssPublicationScope(
                                        2,
                                        "apollo-file",
                                        "SELECTED",
                                        Collections.emptyList(),
                                        Collections.emptyList()));
        OssRuntimeSnapshot snapshot =
                new OssSnapshotCodec()
                        .decode(
                                builder.build(revoked, 2, previous).getPayload(),
                                "test",
                                Instant.now());
        assertThat(snapshot.getTargets()).isEmpty();
        assertThatThrownBy(
                () -> snapshot.boundTarget("apollo-file", "tenant", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void uploadTransferIsPublishedNormalizedAndRevisionBumpIsEnforced() {
        // 空白按 auto 归一。
        when(configs.selectList(null)).thenReturn(Collections.singletonList(config(1)));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(1)));
        OssPublicationDocument blank = builder.build(target, 1, null);
        OssRuntimeSnapshot blankSnapshot =
                new OssSnapshotCodec().decode(blank.getPayload(), "test", Instant.now());
        assertThat(blankSnapshot.target("client-1").getUploadTransfer())
                .isEqualTo(OssUploadTransferEnum.AUTO);
        // 显式 relay 规范化空白后原样带出。
        when(configs.selectList(null))
                .thenReturn(Collections.singletonList(config(2).setUploadTransfer(" relay ")));
        when(bindings.selectList(null)).thenReturn(Collections.singletonList(binding(2)));
        OssPublicationDocument relay = builder.build(target, 1, null);
        OssRuntimeSnapshot relaySnapshot =
                new OssSnapshotCodec().decode(relay.getPayload(), "test", Instant.now());
        assertThat(relaySnapshot.target("client-2").getUploadTransfer())
                .isEqualTo(OssUploadTransferEnum.RELAY);
        // 变更传输方式必须递增配置版本，漏递增时整体拒绝。
        when(configs.selectList(null))
                .thenReturn(
                        Collections.singletonList(config(2).setUploadTransfer("direct").setRevision(2L)));
        OssPublicationDocument bumped = builder.build(target, 2, relay.getPayload());
        when(configs.selectList(null))
                .thenReturn(
                        Collections.singletonList(config(2).setUploadTransfer("relay").setRevision(2L)));
        assertThatThrownBy(() -> builder.build(target, 3, bumped.getPayload()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OSS配置变化必须递增配置版本");
    }

    private static OssStorageConfig config(long id) {
        return new OssStorageConfig()
                .setId(id)
                .setClientId("client-" + id)
                .setPurpose("BUSINESS_ATTACHMENT")
                .setClientType("rustfs")
                .setEndpoint("http://127.0.0.1:9000")
                .setRegion("us-east-1")
                .setBucketName("test-bucket")
                .setObjectPrefix("")
                .setSecretRef("sealed:0123456789abcdef0123456789abcdef")
                .setRevision(1L)
                .setLocationRevision(1L)
                .setFileFormat("[\"pdf\"]")
                .setReadEnabled(1)
                .setWriteEnabled(1)
                .setRetired(0);
    }

    private static OssPurposeBinding binding(long config) {
        return new OssPurposeBinding()
                .setConfigId(config)
                .setServiceCode("apollo-file")
                .setScopeType("PLATFORM")
                .setScopeId("PLATFORM")
                .setPurpose("BUSINESS_ATTACHMENT")
                .setRevision(1L)
                .setEnabled(1);
    }
}
