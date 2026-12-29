package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationDocument;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationScope;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationSnapshotBuilder;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadTransferEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssPurposeBinding;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssPurposeBindingMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageConfigMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.exception.OssPublicationSnapshotMismatchException;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file.OssUploadFormatCodec;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 将权威数据库配置转换为不含凭据的完整版本快照。 保留曾授权绑定和退役配置的历史读取目标，不依赖展示字典的启用状态。
 *
 * @author zhouxinlei
 * @see OssPublicationSnapshotBuilder
 * @since 2026-10-06
 */
@Component
@RequiredArgsConstructor
public class DatabaseOssPublicationSnapshotBuilder implements OssPublicationSnapshotBuilder {

    private final OssStorageConfigMapper configs;

    private final OssPurposeBindingMapper bindings;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public OssPublicationDocument build(
            OssPublicationTargetDefinition target, long version, String previousDocument) {
        OssPublicationScope scope = target.getScope();
        if (scope == null) {
            throw new IllegalStateException("发布目标缺少已校验范围");
        }
        Instant now = Instant.now();
        List<OssStorageConfig> stored = configs.selectList(null);
        List<OssPurposeBinding> bound = bindings.selectList(null);
        Map<Long, OssStorageConfig> byId = new HashMap<>();
        for (OssStorageConfig config : stored) {
            if (scope.getConfigIds().contains(config.getId())) {
                OssPurposeEnum.fromCode(config.getPurpose());
            }
            if (byId.put(config.getId(), config) != null) {
                throw new IllegalStateException("OSS配置标识重复");
            }
        }
        Map<Long, Set<String>> services = new HashMap<>();
        if (previousDocument != null) {
            OssRuntimeSnapshot previous =
                    new OssSnapshotCodec()
                            .decode(previousDocument, target.getEnvironment(), Instant.MIN);
            if (!scope.getServiceCode().equals(previous.getServiceCode())
                    || previous.getPublicationVersion() != version - 1) {
                throw new IllegalStateException("OSS历史发布版本不连续");
            }
            for (OssRuntimeSnapshot.Target old : previous.getTargets()) {
                long configId = Long.parseLong(old.getConfigId());
                if (!scope.getConfigIds().contains(configId)) {
                    continue;
                }
                OssStorageConfig current = byId.get(configId);
                if (current == null
                        || !old.getClientId().equals(current.getClientId())
                        || old.getLocationRevision() != current.getLocationRevision()
                        || !old.getBucketName().equals(current.getBucketName())
                        || !old.getEndpoint().equals(current.getEndpoint())
                        || !old.getObjectPrefix().equals(current.getObjectPrefix())
                        || !old.getClientType().equals(current.getClientType())
                        || !old.getPurpose().equals(current.getPurpose())
                        || !old.getRegion().equals(empty(current.getRegion()))
                        || current.getRevision() == null
                        || current.getRevision() < old.getConfigRevision()) {
                throw new OssPublicationSnapshotMismatchException(
                        OssErrorCodeEnum.PUBLICATION_SNAPSHOT_MISMATCH, "OSS已发布历史配置删除或位置变化");
                }
                if (current.getRevision() == old.getConfigRevision()
                        && (!old.getSecretRef().equals(current.getSecretRef())
                        || !old.getDomain().equals(empty(current.getDomain()))
                        || !Objects.equals(
                        old.getUploadTransfer(),
                        OssUploadTransferEnum.fromCode(current.getUploadTransfer()))
                        || old.isReadEnabled() != flag(current.getReadEnabled())
                        || old.isWriteEnabled()
                        != (flag(current.getWriteEnabled())
                        && !flag(current.getRetired())
                        && !OssUploadFormatCodec.parse(
                                current.getFileFormat())
                        .isEmpty())
                        || !old.getFileFormat()
                        .equals(
                                new TreeSet<>(
                                        OssUploadFormatCodec.parse(
                                                current.getFileFormat()))))) {
                throw new OssPublicationSnapshotMismatchException(
                        OssErrorCodeEnum.PUBLICATION_VERSION_NOT_INCREMENTED, "OSS配置变化必须递增配置版本");
                }
                services.computeIfAbsent(configId, id -> new TreeSet<>())
                        .add(scope.getServiceCode());
            }
        }
        List<Map<String, Object>> publishedBindings = new ArrayList<>();
        for (OssPurposeBinding binding : bound) {
            if (!scope.getServiceCode().equals(binding.getServiceCode())) {
                continue;
            }
            if (OssBindingScopeEnum.TENANT.getCode().equals(binding.getScopeType())
                    && !scope.acceptsTenant(binding.getScopeId())) {
                continue;
            }
            if (!scope.getConfigIds().contains(binding.getConfigId())) {
                continue;
            }
            OssStorageConfig config = byId.get(binding.getConfigId());
            if (config == null || !config.getPurpose().equals(binding.getPurpose())) {
            throw new OssPublicationSnapshotMismatchException(
                    OssErrorCodeEnum.PUBLICATION_BINDING_CONFLICT, "OSS绑定配置不存在或用途冲突");
            }
            // 停用只保留已发布的历史授权，不为首次禁用绑定授予消费资格。
            if (!flag(binding.getEnabled()) && !services.containsKey(config.getId())) {
                continue;
            }
            if (flag(binding.getEnabled())) {
                services.computeIfAbsent(config.getId(), id -> new TreeSet<>())
                        .add(binding.getServiceCode());
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("serviceCode", binding.getServiceCode());
            item.put("scopeType", binding.getScopeType());
            item.put("scopeId", binding.getScopeId());
            item.put("purpose", binding.getPurpose());
            item.put("configId", config.getId().toString());
            item.put("bindingRevision", binding.getRevision());
            item.put("enabled", flag(binding.getEnabled()));
            publishedBindings.add(item);
        }
        List<Map<String, Object>> publishedConfigs = new ArrayList<>();
        for (OssStorageConfig config : stored) {
            // 未授权任何消费服务的配置仅存在管理面，不向业务分发。
            if (!services.containsKey(config.getId())) {
                continue;
            }
            if (config.getSecretRef() == null
                    || !config.getSecretRef()
                    .matches("sealed:[0-9a-f]{32}")) {
                throw new IllegalStateException("OSS数据平面凭据引用非法");
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("configId", config.getId().toString());
            item.put("clientId", config.getClientId());
            item.put("configRevision", config.getRevision());
            item.put("locationRevision", config.getLocationRevision());
            item.put("purpose", config.getPurpose());
            item.put("clientType", config.getClientType());
            item.put("endpoint", config.getEndpoint());
            item.put("region", empty(config.getRegion()));
            item.put("domain", empty(config.getDomain()));
            item.put("bucketName", config.getBucketName());
            item.put("objectPrefix", config.getObjectPrefix());
            item.put("readEnabled", flag(config.getReadEnabled()));
            item.put(
                    "writeEnabled",
                    flag(config.getWriteEnabled())
                            && !flag(config.getRetired())
                            && !OssUploadFormatCodec.parse(config.getFileFormat()).isEmpty());
            item.put("secretRef", config.getSecretRef());
            item.put(
                    "uploadTransfer",
                    OssUploadTransferEnum.fromCode(config.getUploadTransfer()).getCode());
            item.put("fileFormat", OssUploadFormatCodec.parse(config.getFileFormat()));
            item.put("authorizedServices", new ArrayList<>(services.get(config.getId())));
            publishedConfigs.add(item);
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 2);
        root.put("serviceCode", scope.getServiceCode());
        root.put("tenantScope", scope.getTenantScope());
        root.put("tenantIds", new ArrayList<>(scope.getTenantIds()));
        root.put("publicationVersion", version);
        root.put("environment", target.getEnvironment());
        root.put("validUntil", now.plus(Duration.ofDays(30)).toString());
        root.put("configs", publishedConfigs);
        root.put("bindings", publishedBindings);
        OssSnapshotCodec codec = new OssSnapshotCodec();
        String document = codec.encode(root);
        // 同一SDK契约校验完整候选文档；无效配置导致管理事务整体回滚。
        OssRuntimeSnapshot snapshot = codec.decode(document, target.getEnvironment(), now);
        return new OssPublicationDocument(document, snapshot.getSha256());
    }

    private static boolean flag(Integer value) {
        if (value == null || value != 0 && value != 1) {
            throw new IllegalStateException("OSS状态编码非法");
        }
        return value == 1;
    }

    private static String empty(String value) {
        return value == null ? "" : value;
    }

}
