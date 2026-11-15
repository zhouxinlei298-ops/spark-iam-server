package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageCapabilityView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageProfileView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantAuthPageRevisionView;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageAssetRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageProfileRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantAuthPageRevisionRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageProfile;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantAuthPageRevision;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 租户认证页品牌配置应用服务
 * </p>
 * <p>
 * 管理端维护受限草稿；公开页只消费发布指针指向的不可变快照。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-30 01:00:00
 */
@Service
public class TenantAuthPageApplicationService {

    private final TenantAuthPageProfileRepository profileRepository;
    private final TenantAuthPageRevisionRepository revisionRepository;
    private final TenantAuthPageAssetRepository assetRepository;
    private final AuthPageAssetSecurityService assetSecurityService;
    private final TenantAuthPageAppearanceResolver appearanceResolver;
    private final AuthPageSchemaRegistry schemaRegistry;
    private final AuthPageComponentRegistry componentRegistry;
    private final ObjectMapper objectMapper;
    private final AuthenticatedUserContext authenticatedUserContext;

    /**
     * TenantAuthPageApplicationService构造器。
     *
     * @param profileRepository        资料Repository参数
     * @param revisionRepository       修订Repository参数
     * @param assetRepository          资产Repository参数
     * @param assetSecurityService     资源安全服务参数
     * @param appearanceResolver       appearance解析器参数
     * @param schemaRegistry           schema注册表参数
     * @param componentRegistry        组件注册表参数
     * @param objectMapper             objectMapper参数
     * @param authenticatedUserContext authenticated用户上下文参数
     */
    public TenantAuthPageApplicationService(TenantAuthPageProfileRepository profileRepository,
                                            TenantAuthPageRevisionRepository revisionRepository,
                                            TenantAuthPageAssetRepository assetRepository,
                                            AuthPageAssetSecurityService assetSecurityService,
                                            TenantAuthPageAppearanceResolver appearanceResolver,
                                            AuthPageSchemaRegistry schemaRegistry,
                                            AuthPageComponentRegistry componentRegistry,
                                            ObjectMapper objectMapper, AuthenticatedUserContext authenticatedUserContext) {
        this.profileRepository = profileRepository;
        this.revisionRepository = revisionRepository;
        this.assetRepository = assetRepository;
        this.assetSecurityService = assetSecurityService;
        this.appearanceResolver = appearanceResolver;
        this.schemaRegistry = schemaRegistry;
        this.componentRegistry = componentRegistry;
        this.objectMapper = objectMapper;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    /**
     * 查询当前 Schema 能力
     *
     * @return Schema、默认值、布局、背景、限制与组件注册表
     */
    public AuthPageCapabilityView capabilities() {
        List<AuthPageCapabilityView.ComponentView> components = new ArrayList<>();
        for (AuthPageComponentRegistry.ComponentDefinition definition : componentRegistry.components()) {
            components.add(new AuthPageCapabilityView.ComponentView()
                    .setSlot(definition.getSlot())
                    .setComponent(definition.getComponent())
                    .setVariants(definition.getVariants())
                    .setTenantConfigurable(definition.isTenantConfigurable())
                    .setLocked(definition.isLocked())
                    .setAllowedProps(definition.getAllowedProps()));
        }
        Map<String, Integer> limits = new LinkedHashMap<>();
        limits.put("displayName", 80);
        limits.put("login.title", 60);
        limits.put("login.description", 160);
        return new AuthPageCapabilityView()
                .setSchemaVersion(AuthPageSchemaRegistry.SCHEMA_VERSION)
                .setSchema(schemaRegistry.schema())
                .setDefaults(schemaRegistry.defaults())
                .setLayouts(schemaRegistry.layouts())
                .setBackgrounds(schemaRegistry.backgrounds())
                .setLimits(limits)
                .setComponents(components);
    }

    /**
     * 查询当前租户草稿与发布指针
     *
     * @param tenantId 租户 ID
     * @return 管理端品牌配置视图
     */
    public TenantAuthPageProfileView current(String tenantId) {
        requireTenant(tenantId);
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId).orElse(null);
        if (profile == null) {
            return new TenantAuthPageProfileView()
                    .setSchemaVersion(AuthPageSchemaRegistry.SCHEMA_VERSION)
                    .setStatus("DRAFT")
                    .setDraft(schemaRegistry.defaults())
                    .setPublishedVersion(null)
                    .setVersion(null);
        }
        return view(profile);
    }

    /**
     * 管理员只读草稿预览；不读取 interaction_id，也不产生认证动作。
     *
     * @param tenantId 租户ID
     * @param page     分页参数
     * @return 分页结果
     */
    public AuthPageAppearanceView preview(String tenantId, String page) {
        requireTenant(tenantId);
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId).orElse(null);
        ObjectNode snapshot = profile == null || StringUtils.isBlank(profile.getConfigJson())
                ? schemaRegistry.defaults()
                : schemaRegistry.validateAndNormalize(readJson(profile.getConfigJson()));
        validateAssetReferences(tenantId, snapshot);
        return appearanceResolver.appearanceFromSnapshot(snapshot, page);
    }

    /**
     * 保存草稿；不改变已发布指针
     *
     * @param tenantId 租户 ID
     * @param request  品牌配置
     * @return 保存后的管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantAuthPageProfileView saveDraft(String tenantId, JsonNode request) {
        requireTenant(tenantId);
        ObjectNode normalized = schemaRegistry.validateAndNormalize(request);
        validateAssetReferences(tenantId, normalized);
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId)
                .orElseGet(() -> new TenantAuthPageProfile()
                        .setTenantId(tenantId)
                        .setVersion(0)
                        .setStatus("DRAFT"));
        profile.setSchemaVersion(normalized.get("schemaVersion").asText())
                .setConfigJson(writeJson(normalized));
        if (profile.getPublishedVersion() != null) {
            profile.setStatus("PUBLISHED");
        }
        if (profile.getId() == null) {
            if (!profileRepository.save(profile)) {
                throw new IllegalStateException("认证页品牌草稿保存失败");
            }
        } else if (!compareAndSet(profile)) {
            throw new IllegalStateException("认证页品牌草稿已被其他管理员修改，请刷新后重试");
        }
        appearanceResolver.evictProfileCache(tenantId);
        return view(profile);
    }

    /**
     * 发布当前草稿
     *
     * @param tenantId 租户 ID
     * @return 新发布版本
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantAuthPageRevisionView publish(String tenantId) {
        requireTenant(tenantId);
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new IllegalStateException("请先保存认证页品牌草稿"));
        ObjectNode snapshot = schemaRegistry.validateAndNormalize(readJson(profile.getConfigJson()));
        validateAssetReferences(tenantId, snapshot);
        int version = revisionRepository.nextVersion(tenantId);
        TenantAuthPageRevision revision = new TenantAuthPageRevision()
                .setTenantId(tenantId)
                .setVersion(version)
                .setSchemaVersion(snapshot.get("schemaVersion").asText())
                .setSnapshotJson(writeJson(snapshot))
                .setPublishedBy(authenticatedUserContext.requiredUserId())
                .setPublishedAt(LocalDateTime.now());
        if (!revisionRepository.save(revision)) {
            throw new IllegalStateException("认证页品牌发布失败");
        }
        profile.setSchemaVersion(revision.getSchemaVersion())
                .setStatus("PUBLISHED")
                .setPublishedVersion(version);
        if (!compareAndSet(profile)) {
            throw new IllegalStateException("认证页品牌配置已被其他管理员修改，请刷新后重试");
        }
        appearanceResolver.evictProfileCache(tenantId);
        return revisionView(revision);
    }

    /**
     * 将草稿恢复平台默认值并立即生成新的不可变发布版本。
     *
     * @param tenantId 租户ID
     * @return 分页结果
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantAuthPageRevisionView resetAndPublish(String tenantId) {
        requireTenant(tenantId);
        ObjectNode defaults = schemaRegistry.defaults();
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId).orElseGet(() -> new TenantAuthPageProfile()
                .setTenantId(tenantId).setVersion(0).setStatus("DRAFT"));
        profile.setSchemaVersion(AuthPageSchemaRegistry.SCHEMA_VERSION).setConfigJson(writeJson(defaults));
        if (profile.getId() == null) {
            if (!profileRepository.save(profile)) throw new IllegalStateException("认证页品牌默认草稿保存失败");
        } else if (!compareAndSet(profile)) {
            throw new IllegalStateException("认证页品牌配置已被其他管理员修改，请刷新后重试");
        }
        return publish(tenantId);
    }

    /**
     * 查询发布历史
     *
     * @param tenantId 租户 ID
     * @return 发布历史
     */
    public List<TenantAuthPageRevisionView> revisions(String tenantId) {
        requireTenant(tenantId);
        List<TenantAuthPageRevisionView> result = new ArrayList<>();
        for (TenantAuthPageRevision revision : revisionRepository.listByTenantId(tenantId)) {
            result.add(revisionView(revision));
        }
        return result;
    }

    /**
     * 回滚发布指针；不修改草稿，也不改写历史快照
     *
     * @param tenantId 租户 ID
     * @param version  历史版本
     * @return 回滚后的管理视图
     */
    @Transactional(rollbackFor = Exception.class)
    public TenantAuthPageProfileView rollback(String tenantId, Integer version) {
        requireTenant(tenantId);
        if (version == null || version < 1) {
            throw new IllegalArgumentException("发布版本无效");
        }
        TenantAuthPageProfile profile = profileRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new IllegalStateException("租户尚未发布认证页品牌"));
        TenantAuthPageRevision revision = revisionRepository.findByTenantIdAndVersion(tenantId, version)
                .orElseThrow(() -> new IllegalArgumentException("发布版本不存在"));
        schemaRegistry.validateAndNormalize(readJson(revision.getSnapshotJson()));
        validateAssetReferences(tenantId, readJson(revision.getSnapshotJson()));
        profile.setPublishedVersion(revision.getVersion())
                .setSchemaVersion(revision.getSchemaVersion())
                .setStatus("PUBLISHED");
        if (!compareAndSet(profile)) {
            throw new IllegalStateException("认证页品牌配置已被其他管理员修改，请刷新后重试");
        }
        appearanceResolver.evictProfileCache(tenantId);
        return view(profile);
    }

    private boolean compareAndSet(TenantAuthPageProfile profile) {
        int expectedVersion = profile.getVersion() == null ? 0 : profile.getVersion();
        profile.setVersion(expectedVersion + 1);
        LambdaUpdateWrapper<TenantAuthPageProfile> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(TenantAuthPageProfile::getId, profile.getId())
                .eq(TenantAuthPageProfile::getVersion, expectedVersion);
        return profileRepository.update(profile, wrapper);
    }

    private TenantAuthPageProfileView view(TenantAuthPageProfile profile) {
        JsonNode draft;
        try {
            draft = objectMapper.readTree(profile.getConfigJson());
        } catch (Exception exception) {
            draft = schemaRegistry.defaults();
        }
        return new TenantAuthPageProfileView()
                .setSchemaVersion(profile.getSchemaVersion())
                .setStatus(profile.getStatus())
                .setDraft(draft)
                .setPublishedVersion(profile.getPublishedVersion())
                .setVersion(profile.getVersion());
    }

    private TenantAuthPageRevisionView revisionView(TenantAuthPageRevision revision) {
        return new TenantAuthPageRevisionView()
                .setVersion(revision.getVersion())
                .setSchemaVersion(revision.getSchemaVersion())
                .setSnapshot(readJson(revision.getSnapshotJson()))
                .setPublishedBy(revision.getPublishedBy())
                .setPublishedAt(revision.getPublishedAt());
    }

    private JsonNode readJson(String value) {
        try {
            return objectMapper.readTree(value);
        } catch (Exception exception) {
            throw new IllegalArgumentException("认证页品牌配置 JSON 无效", exception);
        }
    }

    private String writeJson(JsonNode value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("认证页品牌配置序列化失败", exception);
        }
    }

    private static void requireTenant(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            throw new SecurityException("缺少受信任租户上下文");
        }
    }

    private void validateAssetReferences(String tenantId, JsonNode config) {
        JsonNode base = config.path("base");
        if (base.has("logoAssetId")) assetSecurityService.requireOwned(tenantId, base.path("logoAssetId").asLong(), "LOGO");
        validateBackgroundAsset(tenantId, base.path("layout").path("background"));
        config.path("pages").fields().forEachRemaining(page -> validateBackgroundAsset(tenantId, page.getValue().path("layout").path("background")));
    }

    private void validateBackgroundAsset(String tenantId, JsonNode background) {
        if ("ASSET".equals(background.path("kind").asText())) {
            assetSecurityService.requireOwned(tenantId, background.path("assetId").asLong(), "BACKGROUND");
            if (background.hasNonNull("darkAssetId")) {
                assetSecurityService.requireOwned(tenantId, background.path("darkAssetId").asLong(), "BACKGROUND");
            }
        }
    }

    /**
     * 删除未被认证页引用的租户资产。
     *
     * <p>发布快照不可变：只要草稿或任一历史版本仍引用该资产就拒绝删除，
     * 避免「发布后删图」导致公开认证页 404。资产行带租户列，物理删除由租户拦截器限定归属。</p>
     *
     * @param tenantId 租户 ID
     * @param assetId  资产主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAsset(String tenantId, Long assetId) {
        requireTenant(tenantId);
        if (assetId == null || assetId < 1) {
            throw new IllegalArgumentException("资产标识无效");
        }
        JsonNode draft = profileRepository.findByTenantId(tenantId)
                .map(TenantAuthPageProfile::getConfigJson)
                .filter(StringUtils::isNotBlank)
                .map(this::readJson)
                .orElse(null);
        if (draft != null && referencesAsset(draft, assetId)) {
            throw new IllegalStateException("资产仍被认证页品牌草稿引用，请先更换草稿中的图片");
        }
        for (TenantAuthPageRevision revision : revisionRepository.listByTenantId(tenantId)) {
            if (StringUtils.isNotBlank(revision.getSnapshotJson()) && referencesAsset(readJson(revision.getSnapshotJson()), assetId)) {
                throw new IllegalStateException("资产仍被认证页发布版本引用，发布快照不可变，无法删除");
            }
        }
        if (!assetRepository.removeById(assetId)) {
            throw new IllegalStateException("认证页资产不存在或删除失败");
        }
    }

    private static boolean referencesAsset(JsonNode node, long assetId) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                if (("logoAssetId".equals(entry.getKey()) || "assetId".equals(entry.getKey()))
                        && entry.getValue().canConvertToLong() && entry.getValue().asLong() == assetId) {
                    return true;
                }
                if (referencesAsset(entry.getValue(), assetId)) {
                    return true;
                }
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                if (referencesAsset(item, assetId)) {
                    return true;
                }
            }
        }
        return false;
    }

}
