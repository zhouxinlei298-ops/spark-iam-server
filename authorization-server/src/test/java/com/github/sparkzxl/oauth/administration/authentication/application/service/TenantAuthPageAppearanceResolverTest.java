package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.Optional;
import java.util.function.Function;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageProfileRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageRevisionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 租户认证分页Appearance解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthPageAppearanceResolverTest {

    private static final String TENANT = "tenant-a";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Mock
    private TenantAuthPageProfileRepository profileRepository;
    @Mock
    private TenantAuthPageRevisionRepository revisionRepository;
    @Mock
    private CacheService cacheService;

    private TenantAuthPageAppearanceResolver resolver() {
        return new TenantAuthPageAppearanceResolver(profileRepository, revisionRepository,
                new AuthPageSchemaRegistry(), new AuthPageComponentRegistry(), OBJECT_MAPPER, cacheService,
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
    }

    /** 读穿透语义：缓存未命中时执行 loader（与 CacheService 实现一致），空值不写缓存。 */
    private void passThroughCache() {
        when(cacheService.get(any(CacheKey.class), org.mockito.ArgumentMatchers.<Function<CacheKey, Object>>any(), eq(false))).thenAnswer(invocation -> {
            Function<CacheKey, Object> loader = invocation.getArgument(1);
            return loader.apply(invocation.getArgument(0));
        });
    }

    @BeforeEach
    void stubCachePassthrough() {
        // lenient：evict 专属用例不经过 get，避免严格桩误报。
        org.mockito.Mockito.lenient().when(cacheService.get(any(CacheKey.class), org.mockito.ArgumentMatchers.<Function<CacheKey, Object>>any(), eq(false)))
                .thenAnswer(invocation -> {
                    Function<CacheKey, Object> loader = invocation.getArgument(1);
                    return loader.apply(invocation.getArgument(0));
                });
    }

    @Test
    void missingProfileUsesPlatformDefaults() {
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.empty());

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isZero();
        assertThat(result.getSchemaVersion()).isEqualTo("2026-11");
        assertThat(result.getTokens()).containsEntry("primaryColor", "#2563eb");
        assertThat(result.getLayout().getVariant()).isEqualTo("CENTERED");
        assertThat(result.getLayout().getBackground().getPreset()).isEqualTo("CALM_BLUE");
        assertThat(result.getLayout().getBackground().getAssetUrl()).isNull();
    }

    @Test
    void draftDoesNotAffectPublicAppearance() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setTenantId(TENANT)
                .setStatus("DRAFT")
                .setSchemaVersion("2026-10")
                .setConfigJson(snapshot())
                .setPublishedVersion(null);
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isZero();
        assertThat(result.getTokens()).containsEntry("primaryColor", "#2563eb");
        assertThat(result.getLayout().getBackground().getPreset()).isEqualTo("CALM_BLUE");
    }

    @Test
    void publishedSnapshotIsProjectedWithoutDraftMetadata() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setTenantId(TENANT)
                .setStatus("PUBLISHED")
                .setSchemaVersion("2026-10")
                .setConfigJson(snapshot())
                .setPublishedVersion(7);
        TenantAuthPageRevision revision = new TenantAuthPageRevision()
                .setTenantId(TENANT)
                .setVersion(7)
                .setSchemaVersion("2026-10")
                .setSnapshotJson(snapshot());
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 7)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isEqualTo(7);
        assertThat(result.getTokens()).containsEntry("primaryColor", "#1d4ed8");
        assertThat(result.getLayout().getVariant()).isEqualTo("SPLIT");
        assertThat(result.getLayout().getBackground().getPreset()).isEqualTo("GRAPHITE");
        assertThat(result.getSlots()).containsKey("header");
        assertThat(String.valueOf(result.getSlots().get("header"))).contains("Data Gateway");
    }

    @Test
    void invalidPublishedSnapshotFallsBackToDefaults() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setTenantId(TENANT)
                .setStatus("PUBLISHED")
                .setSchemaVersion("2026-10")
                .setConfigJson(snapshot())
                .setPublishedVersion(7);
        TenantAuthPageRevision revision = new TenantAuthPageRevision()
                .setTenantId(TENANT)
                .setVersion(7)
                .setSchemaVersion("2026-10")
                .setSnapshotJson("{\"schemaVersion\":\"2026-09\",\"base\":{\"evil\":true}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 7)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isZero();
        assertThat(result.getTokens()).containsEntry("primaryColor", "#2563eb");
        assertThat(result.getLayout().getVariant()).isEqualTo("CENTERED");
    }

    @Test
    void pageOverrideOnlyChangesItsResolvedPage() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setStatus("PUBLISHED").setPublishedVersion(3);
        TenantAuthPageRevision revision = new TenantAuthPageRevision().setTenantId(TENANT).setVersion(3)
                .setSnapshotJson("{\"schemaVersion\":\"2026-10\",\"base\":{\"tokens\":{\"primaryColor\":\"#1d4ed8\"}},\"pages\":{\"consent\":{\"tokens\":{\"primaryColor\":\"#0f766e\"}}}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 3)).thenReturn(Optional.of(revision));
        assertThat(resolver().appearance(TENANT, "LOGIN").getTokens()).containsEntry("primaryColor", "#1d4ed8");
        assertThat(resolver().appearance(TENANT, "CONSENT").getTokens()).containsEntry("primaryColor", "#0f766e");
    }

    @Test
    void projectsMultilingualContentAndSameOriginAssetUrls() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setStatus("PUBLISHED").setPublishedVersion(4);
        TenantAuthPageRevision revision = new TenantAuthPageRevision().setTenantId(TENANT).setVersion(4)
                .setSnapshotJson("{\"schemaVersion\":\"2026-10\",\"base\":{\"logoAssetId\":12,"
                        + "\"layout\":{\"background\":{\"kind\":\"ASSET\",\"assetId\":34}},"
                        + "\"content\":{\"en-US\":{\"login.title\":\"Sign in to Data Gateway\"}}}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 4)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        Object english = result.getContent().get("en-US");
        assertThat(english).isInstanceOf(java.util.Map.class);
        assertThat(((java.util.Map<?, ?>) english).get("login.title")).isEqualTo("Sign in to Data Gateway");
        assertThat(result.getLayout().getBackground().getAssetUrl()).isEqualTo("/public/auth-assets/34");
        assertThat(String.valueOf(result.getSlots().get("header"))).contains("/public/auth-assets/12");
    }

    @Test
    void projectsPortalFormLayoutWithPortalBlueBackground() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setStatus("PUBLISHED").setPublishedVersion(6);
        TenantAuthPageRevision revision = new TenantAuthPageRevision().setTenantId(TENANT).setVersion(6)
                .setSnapshotJson("{\"schemaVersion\":\"2026-10\",\"base\":{\"displayName\":\"Spark统一认证管理平台\","
                        + "\"layout\":{\"variant\":\"PORTAL_FORM\",\"background\":{\"kind\":\"PRESET\",\"preset\":\"PORTAL_BLUE\"}}}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 6)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isEqualTo(6);
        assertThat(result.getSchemaVersion()).isEqualTo("2026-11");
        assertThat(result.getLayout().getVariant()).isEqualTo("PORTAL_FORM");
        assertThat(result.getLayout().getBackground().getPreset()).isEqualTo("PORTAL_BLUE");
        assertThat(result.getSlots()).doesNotContainKey("aside");
        assertThat(String.valueOf(result.getSlots().get("preForm")))
                .contains("SECURITY_NOTICE")
                .contains("locked=true");
    }

    @Test
    void portalFormSnapshotWithAsideIsRejectedAndFallsBackToDefaults() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setStatus("PUBLISHED").setPublishedVersion(6);
        TenantAuthPageRevision revision = new TenantAuthPageRevision().setTenantId(TENANT).setVersion(6)
                .setSnapshotJson("{\"schemaVersion\":\"2026-11\",\"base\":{\"layout\":{\"variant\":\"PORTAL_FORM\"},"
                        + "\"slots\":{\"aside\":[{\"component\":\"BRAND_INTRO\",\"variant\":\"STATEMENT\"}]}}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 6)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isZero();
        assertThat(result.getLayout().getVariant()).isEqualTo("CENTERED");
        assertThat(result.getLayout().getBackground().getPreset()).isEqualTo("CALM_BLUE");
    }

    @Test
    void securityNoticeCannotBeRemovedFromPublicProjection() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile().setTenantId(TENANT).setStatus("PUBLISHED").setPublishedVersion(5);
        TenantAuthPageRevision revision = new TenantAuthPageRevision().setTenantId(TENANT).setVersion(5)
                .setSnapshotJson("{\"schemaVersion\":\"2026-10\",\"base\":{},\"pages\":{\"login\":{\"slots\":{}}}}");
        when(profileRepository.findByTenantId(TENANT)).thenReturn(Optional.of(profile));
        when(revisionRepository.findByTenantIdAndVersion(TENANT, 5)).thenReturn(Optional.of(revision));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(String.valueOf(result.getSlots().get("preForm")))
                .contains("SECURITY_NOTICE")
                .contains("locked=true");
    }

    @Test
    void appearanceRepositoryFailureDoesNotBlockAuthenticationPolicy() {
        when(profileRepository.findByTenantId(TENANT)).thenThrow(new IllegalStateException("database unavailable"));

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isZero();
        assertThat(result.getSchemaVersion()).isEqualTo("2026-11");
        assertThat(result.getTokens()).containsEntry("primaryColor", "#2563eb");
        assertThat(result.getLayout().getVariant()).isEqualTo("CENTERED");
    }

    private String snapshot() {
        return "{\"schemaVersion\":\"2026-09\",\"base\":{"
                + "\"displayName\":\"Data Gateway\","
                + "\"tokens\":{\"primaryColor\":\"#1D4ED8\"},"
                + "\"layout\":{\"variant\":\"SPLIT\",\"background\":{\"kind\":\"PRESET\",\"preset\":\"GRAPHITE\"}},"
                + "\"content\":{\"zh-CN\":{\"login.title\":\"Data Gateway 登录\",\"login.description\":\"使用统一身份继续\"}}"
                + "}}";
    }

    @Test
    void cachedProfileAndRevisionServeProjectionWithoutRepositoryQueries() {
        TenantAuthPageProfile profile = new TenantAuthPageProfile()
                .setTenantId(TENANT)
                .setStatus("PUBLISHED")
                .setSchemaVersion("2026-10")
                .setPublishedVersion(7);
        TenantAuthPageRevision revision = new TenantAuthPageRevision()
                .setTenantId(TENANT)
                .setVersion(7)
                .setSchemaVersion("2026-10")
                .setSnapshotJson(snapshot());
        when(cacheService.get(any(CacheKey.class), org.mockito.ArgumentMatchers.<Function<CacheKey, Object>>any(), eq(false))).thenReturn(profile, revision);

        AuthPageAppearanceView result = resolver().appearance(TENANT, "LOGIN");

        assertThat(result.getVersion()).isEqualTo(7);
        assertThat(result.getTokens()).containsEntry("primaryColor", "#1d4ed8");
        verifyNoInteractions(profileRepository, revisionRepository);
    }

    @Test
    void evictProfileCacheDelegatesToCacheService() {
        resolver().evictProfileCache(TENANT);

        verify(cacheService, times(1)).del(any(CacheKey.class));
    }

    @Test
    void evictFailurePropagatesSoTheWriteTransactionRollsBack() {
        org.mockito.Mockito.doThrow(new IllegalStateException("redis unavailable"))
                .when(cacheService).del(any(CacheKey.class));

        assertThatThrownBy(() -> resolver().evictProfileCache(TENANT)).isInstanceOf(IllegalStateException.class);
    }
}
