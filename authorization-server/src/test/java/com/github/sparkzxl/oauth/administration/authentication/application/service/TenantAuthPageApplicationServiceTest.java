package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageCapabilityView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageProfileView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageRevisionView;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageProfileRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageRevisionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 租户认证分页应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthPageApplicationServiceTest {

    private static final String TENANT = "tenant-a";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Mock
    private TenantAuthPageProfileRepository profileRepository;
    @Mock
    private TenantAuthPageRevisionRepository revisionRepository;
    @Mock
    private TenantAuthPageAssetRepository assetRepository;
    @Mock
    private AuthPageAssetSecurityService assetSecurityService;
    @Mock
    private TenantAuthPageAppearanceResolver appearanceResolver;
    @Mock
    private AuthenticatedUserContext authenticatedUserContext;

    private TenantAuthPageApplicationService service() {
        return new TenantAuthPageApplicationService(profileRepository, revisionRepository, assetRepository, assetSecurityService,
                appearanceResolver, new AuthPageSchemaRegistry(), new AuthPageComponentRegistry(), OBJECT_MAPPER,
                authenticatedUserContext);
    }

    @Test
    void capabilitiesAreDerivedFromTheSchemaRegistry() {
        AuthPageCapabilityView result = service().capabilities();

        assertThat(result.getSchema().at("/properties/base/additionalProperties").asBoolean()).isFalse();
        assertThat(result.getSchemaVersion()).isEqualTo("2026-11");
        assertThat(result.getLayouts()).containsExactly("CENTERED", "SPLIT", "MINIMAL", "COMPACT", "SHOWCASE", "PORTAL_FORM");
        assertThat(result.getBackgrounds())
                .containsExactly("CALM_BLUE", "AURORA", "GRAPHITE", "SUNRISE", "MIDNIGHT", "PORTAL_BLUE");
        assertThat(result.getDefaults().at("/base/layout/variant").asText()).isEqualTo("CENTERED");
        assertThat(result.getDefaults().at("/base/layout/background/preset").asText()).isEqualTo("CALM_BLUE");
    }

    @Test
    void saveDraftCreatesProfileWithoutPublishingRevision() throws Exception {
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(profileRepository.save(any(TenantAuthPageProfile.class))).thenAnswer(invocation -> {
            TenantAuthPageProfile profile = invocation.getArgument(0);
            profile.setId(1L);
            return true;
        });

        TenantAuthPageProfileView result = service().saveDraft(TENANT, request());

        assertThat(result.getPublishedVersion()).isNull();
        assertThat(result.getStatus()).isEqualTo("DRAFT");
        assertThat(result.getDraft().at("/base/displayName").asText()).isEqualTo("Data Gateway");
        verify(revisionRepository, org.mockito.Mockito.never()).save(any(TenantAuthPageRevision.class));
    }

    @Test
    void saveDraftDoesNotMovePublishedPointer() throws Exception {
        TenantAuthPageProfile profile = profile(4, 3);
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(profileRepository.update(any(TenantAuthPageProfile.class), any(LambdaUpdateWrapper.class)))
                .thenReturn(true);

        TenantAuthPageProfileView result = service().saveDraft(TENANT, request());

        assertThat(result.getPublishedVersion()).isEqualTo(3);
        assertThat(result.getStatus()).isEqualTo("PUBLISHED");
        assertThat(result.getVersion()).isEqualTo(5);
        verify(revisionRepository, org.mockito.Mockito.never()).save(any(TenantAuthPageRevision.class));
        org.mockito.Mockito.verify(appearanceResolver).evictProfileCache(TENANT);
    }

    @Test
    void publishCreatesImmutableSnapshotAndMovesPointer() {
        TenantAuthPageProfile profile = profile(4, 3);
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.nextVersion(TENANT)).thenReturn(4);
        when(revisionRepository.save(any(TenantAuthPageRevision.class))).thenReturn(true);
        when(profileRepository.update(any(TenantAuthPageProfile.class), any(LambdaUpdateWrapper.class)))
                .thenReturn(true);

        TenantAuthPageRevisionView result = service().publish(TENANT);

        ArgumentCaptor<TenantAuthPageRevision> revisionCaptor =
                ArgumentCaptor.forClass(TenantAuthPageRevision.class);
        verify(revisionRepository).save(revisionCaptor.capture());
        assertThat(result.getVersion()).isEqualTo(4);
        assertThat(revisionCaptor.getValue().getTenantId()).isEqualTo(TENANT);
        assertThat(revisionCaptor.getValue().getSnapshotJson()).contains("Data Gateway");
        assertThat(profile.getPublishedVersion()).isEqualTo(4);
        assertThat(profile.getStatus()).isEqualTo("PUBLISHED");
        assertThat(profile.getVersion()).isEqualTo(5);
        org.mockito.Mockito.verify(appearanceResolver).evictProfileCache(TENANT);
    }

    @Test
    void portalFormDraftIsNormalizedTo2026_11AndPublishedAsImmutableSnapshot() throws Exception {
        TenantAuthPageProfile profile = profile(4, 3);
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(profileRepository.update(any(TenantAuthPageProfile.class), any(LambdaUpdateWrapper.class)))
                .thenReturn(true);

        TenantAuthPageProfileView draft = service().saveDraft(TENANT, OBJECT_MAPPER.readTree(
                "{\"schemaVersion\":\"2026-10\",\"base\":{\"layout\":{\"variant\":\"PORTAL_FORM\","
                        + "\"background\":{\"preset\":\"PORTAL_BLUE\"}}}}"));

        assertThat(draft.getDraft().at("/schemaVersion").asText()).isEqualTo("2026-11");
        assertThat(draft.getDraft().at("/base/layout/variant").asText()).isEqualTo("PORTAL_FORM");
        assertThat(draft.getDraft().at("/base/layout/background/preset").asText()).isEqualTo("PORTAL_BLUE");

        when(revisionRepository.nextVersion(TENANT)).thenReturn(4);
        when(revisionRepository.save(any(TenantAuthPageRevision.class))).thenReturn(true);

        TenantAuthPageRevisionView published = service().publish(TENANT);

        ArgumentCaptor<TenantAuthPageRevision> revisionCaptor =
                ArgumentCaptor.forClass(TenantAuthPageRevision.class);
        verify(revisionRepository).save(revisionCaptor.capture());
        assertThat(published.getSchemaVersion()).isEqualTo("2026-11");
        assertThat(revisionCaptor.getValue().getSnapshotJson()).contains("2026-11", "PORTAL_FORM", "PORTAL_BLUE");
    }

    @Test
    void rollbackOnlyMovesPointerAndDoesNotRewriteHistory() {
        TenantAuthPageProfile profile = profile(5, 4);
        TenantAuthPageRevision revision = new TenantAuthPageRevision()
                .setTenantId(TENANT)
                .setVersion(2)
                .setSchemaVersion("2026-09")
                .setSnapshotJson(snapshot());
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 2)).thenReturn(Optional.of(revision));
        when(profileRepository.update(any(TenantAuthPageProfile.class), any(LambdaUpdateWrapper.class)))
                .thenReturn(true);

        TenantAuthPageProfileView result = service().rollback(TENANT, 2);

        assertThat(result.getPublishedVersion()).isEqualTo(2);
        assertThat(profile.getPublishedVersion()).isEqualTo(2);
        assertThat(profile.getVersion()).isEqualTo(6);
        verify(revisionRepository, org.mockito.Mockito.never()).save(any(TenantAuthPageRevision.class));
        verify(revisionRepository, org.mockito.Mockito.never()).updateById(any(TenantAuthPageRevision.class));
        org.mockito.Mockito.verify(appearanceResolver).evictProfileCache(TENANT);
    }

    @Test
    void schemaRejectsUnknownComponentPropsAndUnregisteredComponents() throws Exception {
        assertThatThrownBy(() -> new AuthPageSchemaRegistry().validateAndNormalize(OBJECT_MAPPER.readTree(
                "{\"schemaVersion\":\"2026-10\",\"base\":{\"slots\":{\"postForm\":[{\"component\":\"HELP_LINK\",\"variant\":\"TEXT\",\"props\":{\"url\":\"https://evil.example\"}}]}}}")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Props");
        assertThatThrownBy(() -> new AuthPageSchemaRegistry().validateAndNormalize(OBJECT_MAPPER.readTree(
                "{\"schemaVersion\":\"2026-10\",\"base\":{\"slots\":{\"header\":[{\"component\":\"CUSTOM_HTML\",\"variant\":\"DEFAULT\"}]}}}")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("不受支持");
    }

    @Test
    void draftChecksAssetOwnershipBeforePersisting() throws Exception {
        doThrow(new IllegalArgumentException("asset rejected")).when(assetSecurityService).requireOwned(TENANT, 1L, "LOGO");
        assertThatThrownBy(() -> service().saveDraft(TENANT, OBJECT_MAPPER.readTree("{\"schemaVersion\":\"2026-10\",\"base\":{\"logoAssetId\":1}}")))
                .isInstanceOf(IllegalArgumentException.class);
    }


    private TenantAuthPageProfile profile(int version, Integer publishedVersion) {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setId(10L)
                .setTenantId(TENANT)
                .setVersion(version)
                .setStatus(publishedVersion == null ? "DRAFT" : "PUBLISHED")
                .setSchemaVersion("2026-09")
                .setConfigJson(snapshot())
                .setPublishedVersion(publishedVersion);
        return profile;
    }

    private com.fasterxml.jackson.databind.JsonNode request() throws Exception {
        return OBJECT_MAPPER.readTree(snapshot());
    }

    private String snapshot() {
        return "{\"schemaVersion\":\"2026-09\",\"base\":{\"displayName\":\"Data Gateway\"}}";
    }

    @Test
    void deleteAssetRejectsWhenDraftStillReferencesIt() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setVersion(1)
                .setConfigJson("{\"schemaVersion\":\"2026-11\",\"base\":{\"logoAssetId\":9}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> service().deleteAsset(TENANT, 9L)).isInstanceOf(IllegalStateException.class);
        org.mockito.Mockito.verify(assetRepository, org.mockito.Mockito.never()).removeById(9L);
    }

    @Test
    void deleteAssetRejectsWhenAnyRevisionStillReferencesIt() {
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(revisionRepository.listByTenantId(TENANT)).thenReturn(java.util.Collections.singletonList(
                new TenantAuthPageRevision().setTenantId(TENANT).setVersion(1).setSnapshotJson(
                        "{\"schemaVersion\":\"2026-11\",\"base\":{\"layout\":{\"background\":{\"kind\":\"ASSET\",\"assetId\":5}}}}")));

        assertThatThrownBy(() -> service().deleteAsset(TENANT, 5L)).isInstanceOf(IllegalStateException.class);
        org.mockito.Mockito.verify(assetRepository, org.mockito.Mockito.never()).removeById(5L);
    }

    @Test
    void deleteAssetRemovesUnreferencedAsset() {
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(revisionRepository.listByTenantId(TENANT)).thenReturn(java.util.Collections.emptyList());
        when(assetRepository.removeById(7L)).thenReturn(true);

        service().deleteAsset(TENANT, 7L);

        org.mockito.Mockito.verify(assetRepository).removeById(7L);
    }

    @Test
    void draftValidatesDarkBackgroundAssetOwnership() throws Exception {
        // 亮色资产(1)无桩放行,只让暗色资产(2)校验失败;lenient 避免首调用严格桩误报。
        org.mockito.Mockito.lenient().doThrow(new IllegalArgumentException("asset rejected"))
                .when(assetSecurityService).requireOwned(TENANT, 2L, "BACKGROUND");

        assertThatThrownBy(() -> service().saveDraft(TENANT, OBJECT_MAPPER.readTree(
                "{\"schemaVersion\":\"2026-11\",\"base\":{\"layout\":{\"background\":{\"kind\":\"ASSET\",\"assetId\":1,\"darkAssetId\":2}}}}")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
