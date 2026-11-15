package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.sparkzxl.cache.service.CacheService;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.*;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageProfileRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageRevisionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AuthCacheKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 公开认证页品牌投影解析器
 * </p>
 * <p>
 * 只读取当前发布指针指向的不可变快照；读取或校验失败时使用平台默认值。
 * </p>
 * <p>
 * 配置行与发布快照行按普通实体缓存（与 {@code TenantAuthPolicyProjectionProvider} 同款）：
 * 已发布租户的公开投影稳态零 SQL；快照行按版本不可变，无需主动失效，
 * 租户注销由 {@code TenantCacheEvictionService} 按前缀清理；配置行在
 * 保存草稿/发布/回滚后由 {@code TenantAuthPageApplicationService} 调用 {@link #evictProfileCache(String)}。
 * 兜底 TTL 只覆盖带外改库；空值不进缓存，未配品牌租户维持每次一行指针查询。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Service
public class TenantAuthPageAppearanceResolver {

    private static final Logger log = LoggerFactory.getLogger(TenantAuthPageAppearanceResolver.class);

    private final TenantAuthPageProfileRepository profileRepository;
    private final TenantAuthPageRevisionRepository revisionRepository;
    private final AuthPageSchemaRegistry schemaRegistry;
    private final AuthPageComponentRegistry componentRegistry;
    private final ObjectMapper objectMapper;
    private final CacheService cacheService;
    private final MeterRegistry meterRegistry;

    /**
     * TenantAuthPageAppearanceResolver构造器。
     *
     * @param profileRepository  资料Repository参数
     * @param revisionRepository 修订Repository参数
     * @param schemaRegistry     schema注册表参数
     * @param componentRegistry  组件注册表参数
     * @param objectMapper       objectMapper参数
     * @param cacheService       缓存服务参数
     * @param meterRegistry      指标注册器参数
     */
    public TenantAuthPageAppearanceResolver(TenantAuthPageProfileRepository profileRepository,
                                            TenantAuthPageRevisionRepository revisionRepository,
                                            AuthPageSchemaRegistry schemaRegistry,
                                            AuthPageComponentRegistry componentRegistry,
                                            ObjectMapper objectMapper,
                                            CacheService cacheService,
                                            MeterRegistry meterRegistry) {
        this.profileRepository = profileRepository;
        this.revisionRepository = revisionRepository;
        this.schemaRegistry = schemaRegistry;
        this.componentRegistry = componentRegistry;
        this.objectMapper = objectMapper;
        this.cacheService = cacheService;
        this.meterRegistry = meterRegistry;
    }

    private static void ensureMandatorySecurityNotice(Map<String, Object> slots) {
        Object existing = slots.get("preForm");
        if (existing instanceof List && ((List<?>) existing).stream()
                .anyMatch(item -> item instanceof Map && "SECURITY_NOTICE".equals(((Map<?, ?>) item).get("component")))) {
            return;
        }
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("description", "请确认浏览器地址正确，不要向他人泄露验证码。");
        Map<String, Object> component = new LinkedHashMap<>();
        component.put("component", "SECURITY_NOTICE");
        component.put("variant", "STANDARD");
        component.put("props", props);
        component.put("locked", true);
        List<Object> entries = new java.util.ArrayList<>();
        entries.add(component);
        slots.put("preForm", entries);
    }

    private static void mergeObject(ObjectNode target, JsonNode override) {
        if (!override.isObject()) return;
        override.fields().forEachRemaining(entry -> target.set(entry.getKey(), entry.getValue()));
    }

    /**
     * 解析公开品牌投影
     *
     * @param tenantId 租户 ID
     * @param page     页面类型
     * @return 已发布或平台默认品牌投影
     */
    public AuthPageAppearanceView appearance(String tenantId, String page) {
        PublishedSnapshot published;
        try {
            published = publishedSnapshot(tenantId);
        } catch (Exception exception) {
            log.warn("Failed to load published tenant auth page appearance for tenant {}", tenantId, exception);
            published = PublishedSnapshot.defaultSnapshot(schemaRegistry.defaults());
        }
        return project(published, page);
    }

    /**
     * 管理员只读预览：只解析已保存草稿，不读取交互上下文。
     *
     * @param snapshot 快照参数
     * @param page     分页参数
     * @return 分页结果
     */
    public AuthPageAppearanceView appearanceFromSnapshot(ObjectNode snapshot, String page) {
        return project(new PublishedSnapshot(0, snapshot), page);
    }

    private AuthPageAppearanceView project(PublishedSnapshot published, String page) {
        ObjectNode base = resolvedBase(published.snapshot, page);
        JsonNode tokens = base.path("tokens");
        JsonNode layout = base.path("layout");
        JsonNode background = layout.path("background");
        JsonNode content = base.path("content").path("zh-CN");

        Map<String, String> tokenValues = new LinkedHashMap<>();
        tokens.fields().forEachRemaining(entry -> tokenValues.put(entry.getKey(), entry.getValue().asText()));
        AuthPageAppearanceView result = new AuthPageAppearanceView()
                .setVersion(published.version)
                .setSchemaVersion(published.snapshot.path("schemaVersion").asText())
                .setResolvedPage(page)
                .setTokens(tokenValues)
                .setContent(objectMapper.convertValue(base.path("content"), Map.class))
                .setLayout(new AuthPageAppearanceView.LayoutView()
                        .setVariant(layout.path("variant").asText())
                        .setBackground(new AuthPageAppearanceView.BackgroundView()
                                .setKind(background.path("kind").asText())
                                .setPreset(background.path("preset").asText())
                                .setAssetUrl("ASSET".equals(background.path("kind").asText()) ? "/public/auth-assets/" + background.path("assetId").asLong() : null)
                                .setDarkAssetUrl("ASSET".equals(background.path("kind").asText()) && background.hasNonNull("darkAssetId")
                                        ? "/public/auth-assets/" + background.path("darkAssetId").asLong() : null)));

        Map<String, Object> slots = new LinkedHashMap<>();
        base.path("slots").fields().forEachRemaining(entry -> slots.put(entry.getKey(), objectMapper.convertValue(entry.getValue(), Object.class)));
        if (!slots.containsKey("header")) {
            AuthPageComponentRegistry.ComponentDefinition brandHeader = componentRegistry.brandHeader();
            Map<String, Object> props = new LinkedHashMap<>();
            props.put("displayName", base.path("displayName").asText());
            props.put("title", content.path("login.title").asText());
            props.put("description", content.path("login.description").asText());
            if (base.has("logoAssetId")) props.put("logoAssetUrl", "/public/auth-assets/" + base.path("logoAssetId").asLong());
            Map<String, Object> component = new LinkedHashMap<>();
            component.put("component", brandHeader.getComponent());
            component.put("variant", "LOGO_TITLE");
            component.put("props", props);
            slots.put("header", Collections.singletonList(component));
        }
        ensureMandatorySecurityNotice(slots);
        return result.setSlots(slots);
    }

    private ObjectNode resolvedBase(ObjectNode snapshot, String page) {
        ObjectNode base = snapshot.path("base").deepCopy();
        JsonNode override = snapshot.path("pages").path(page == null ? "" : page.toLowerCase(java.util.Locale.ROOT));
        if (!override.isObject()) return base;
        for (String field : new String[]{"tokens", "layout", "slots"}) {
            if (override.has(field)) mergeObject(base.with(field), override.path(field));
        }
        if (override.has("content")) {
            ObjectNode content = base.with("content");
            override.path("content").fields().forEachRemaining(language -> mergeObject(content.with(language.getKey()), language.getValue()));
        }
        return base;
    }

    private PublishedSnapshot publishedSnapshot(String tenantId) {
        // 空值不进缓存（cacheNull=false）：未配品牌租户保持每次一行指针查询，与缓存前行为持平。
        boolean[] profileMiss = {false};
        TenantAuthPageProfile profile = cacheService.get(AuthCacheKey.tenantAuthPageProfileKey(tenantId),
                key -> {
                    profileMiss[0] = true;
                    return profileRepository.findByTenantId(tenantId).orElse(null);
                }, false);
        recordCacheOutcome("profile", profileMiss[0]);
        if (profile == null || "DISABLED".equals(profile.getStatus()) || profile.getPublishedVersion() == null) {
            meterRegistry.counter("authpage.appearance.projection", "result", "default").increment();
            return PublishedSnapshot.defaultSnapshot(schemaRegistry.defaults());
        }
        Integer publishedVersion = profile.getPublishedVersion();
        boolean[] revisionMiss = {false};
        TenantAuthPageRevision revision = cacheService.get(
                AuthCacheKey.tenantAuthPageRevisionKey(tenantId, publishedVersion),
                key -> {
                    revisionMiss[0] = true;
                    return revisionRepository.findByTenantIdAndVersion(tenantId, publishedVersion).orElse(null);
                }, false);
        recordCacheOutcome("revision", revisionMiss[0]);
        if (revision == null) {
            meterRegistry.counter("authpage.appearance.projection", "result", "default").increment();
            return PublishedSnapshot.defaultSnapshot(schemaRegistry.defaults());
        }
        try {
            JsonNode snapshot = objectMapper.readTree(revision.getSnapshotJson());
            PublishedSnapshot published = new PublishedSnapshot(revision.getVersion(),
                    schemaRegistry.validateAndNormalize(snapshot));
            meterRegistry.counter("authpage.appearance.projection", "result", "published").increment();
            return published;
        } catch (Exception exception) {
            log.warn("Invalid published tenant auth page appearance snapshot for tenant {}", tenantId, exception);
            meterRegistry.counter("authpage.appearance.projection", "result", "default").increment();
            return PublishedSnapshot.defaultSnapshot(schemaRegistry.defaults());
        }
    }

    private void recordCacheOutcome(String row, boolean miss) {
        meterRegistry.counter("authpage.appearance.cache", "row", row, "result", miss ? "miss" : "hit").increment();
    }

    /**
     * 失效指定租户的认证页配置行缓存。
     *
     * <p>保存草稿、发布与回滚后必须调用；失效失败抛出异常，由调用方的写事务回滚——
     * 陈旧的发布指针比发布失败更危险。</p>
     *
     * @param tenantId 租户标识
     */
    public void evictProfileCache(String tenantId) {
        try {
            cacheService.del(AuthCacheKey.tenantAuthPageProfileKey(tenantId));
        } catch (RuntimeException exception) {
            log.error("Failed to evict tenant auth page profile cache | tenantId={}", tenantId, exception);
            throw exception;
        }
    }

    /**
     * Published快照。
     *
     * @author zhouxinlei
     * @since 2026-08-30
     */
    private static final class PublishedSnapshot {
        private final int version;
        private final ObjectNode snapshot;

        private PublishedSnapshot(int version, ObjectNode snapshot) {
            this.version = version;
            this.snapshot = snapshot;
        }

        private static PublishedSnapshot defaultSnapshot(ObjectNode snapshot) {
            return new PublishedSnapshot(0, snapshot);
        }
    }
}
