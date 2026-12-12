package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationStatus;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssConfigPublicationRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssConfigPublication;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageConfig;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.exception.OssConcurrentModificationException;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket.OssStorageCheckStatementState;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file.OssUploadFormatCodec;
import org.springframework.stereotype.Component;

/**
 * 已鉴权全局管理持久化适配；版本条件更新防止并发覆盖。
 *
 * @author zhouxinlei
 * @see OssManagementRepository
 * @since 2026-10-07
 */
@Component
@RequiredArgsConstructor
public class OssManagementRepositoryAdapter implements OssManagementRepository {

    private static final ObjectMapper JSON_READER = new ObjectMapper()
            .enable(com.fasterxml.jackson.core.JsonParser.Feature.STRICT_DUPLICATE_DETECTION);

    /**
     * 历史快照单批读取上限，限制解析时的内存占用。
     */
    private static final int PUBLICATION_READ_BATCH_SIZE = 100;

    /**
     * 绑定初始业务修订版本。
     */
    private static final long BINDING_INITIAL_REVISION = 1L;

    /**
     * 绑定初始乐观锁版本。
     */
    private static final long BINDING_INITIAL_VERSION = 0L;

    private final OssStorageConfigMapper mapper;

    private final OssStorageCheckTaskMapper checkTaskMapper;

    private final DictMapper dictMapper;

    private final OssPurposeBindingMapper purposeBindingMapper;

    private final OssPublicationTargetMapper publicationTargetMapper;

    private final OssPublicationConfigMapper publicationConfigMapper;

    private final OssConfigPublicationRepository configPublicationRepository;

    private final OssUploadRecordMapper uploadRecordMapper;

    private final OssUploadSessionMapper uploadSessionMapper;

    /**
     * 读取受控管理记录列表。
     *
     * @param page  管理分页参数
     * @param query 配置名称及客户端标识等查询条件
     * @return 管理记录列表
     */
    public Page<OssStorageDefinition> page(
            Page<OssStorageDefinition> page, OssStorageConfigQuery query) {
        Page<OssStorageConfig> rows =
                mapper.findManagementPage(
                        new Page<>(page.getCurrent(), page.getSize()), query);
        Page<OssStorageDefinition> result =
                new Page<>(page.getCurrent(), page.getSize(), rows.getTotal());
        List<OssStorageDefinition> values = new ArrayList<>();
        for (OssStorageConfig row : rows.getRecords()) {
            values.add(definition(row));
        }
        result.setRecords(values);
        return result;
    }

    /**
     * 按主键读取管理配置，不持有行锁。
     *
     * @param id 全局存储配置主键
     * @return 配置定义，记录不存在时返回null
     */
    public OssStorageDefinition find(long id) {
        List<OssStorageConfig> rows = mapper.findManagementById(id);
        return rows.isEmpty() ? null : definition(rows.get(0));
    }

    /**
     * 通过版本 CAS 取得配置事务修改权；调用方必须保持到事务结束。
     *
     * @param id 受控记录主键
     * @return 原版本配置快照，配置不存在时返回null
     */
    public OssStorageDefinition claimVersion(long id) {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()
                || org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("configuration claim requires a writable transaction");
        }
        List<OssStorageConfig> rows = mapper.findManagementById(id);
        if (rows.isEmpty()) { return null; }
        OssStorageConfig previous = rows.get(0);
        if (mapper.advanceConfigurationVersion(id, previous.getVersion()) != 1) {
            throw new OssConcurrentModificationException();
        }
        // 返回原版本供管理命令校验；数据库已预留 version+1，提交业务变更时复用该版本。
        return definition(previous);
    }

    /**
     * 检查配置是否已被挂载、任务、会话或附件引用。
     *
     * @param id 受控记录主键
     * @return 存在挂载、历史记录或任务引用时返回true
     */
    public boolean referenced(long id) {
        return publicationConfigMapper.countByConfigId(id) > 0
                || purposeBindingMapper.countByConfigId(id) > 0
                || uploadRecordMapper.countByConfigId(id) > 0
                || uploadSessionMapper.countByConfigId(id) > 0
                || checkTaskMapper.countActiveByConfigId(
                id, OssStorageCheckStatementState.defaults()) > 0
                || publishedReferenceExists(id);
    }

    private boolean publishedReferenceExists(long configId) {
        long afterId = 0;
        while (true) {
            List<OssConfigPublication> batch = configPublicationRepository.findPublishedPayloads(
                    OssPublicationTaskStatusEnum.PUBLISHED.getCode(), afterId, PUBLICATION_READ_BATCH_SIZE);
            for (OssConfigPublication publication : batch) {
                if (payloadReferencesConfig(publication.getPayloadJson(), configId)) {
                    return true;
                }
                afterId = publication.getId();
            }
            if (batch.size() < PUBLICATION_READ_BATCH_SIZE) {
                return false;
            }
        }
    }

    private boolean payloadReferencesConfig(String payload, long configId) {
        if (payload == null || payload.trim().isEmpty()) {
            throw new IllegalStateException("历史OSS快照为空，无法确认配置引用");
        }
        try {
            JsonNode root = JSON_READER.readTree(payload);
            if (root == null || !root.isObject() || !root.path("configs").isArray()) {
                throw new IllegalStateException("历史OSS快照结构非法");
            }
            boolean referenced = false;
            for (JsonNode config : root.path("configs")) {
                JsonNode id = config.path("configId");
                long parsed;
                if (id.isTextual() && id.textValue().matches("[1-9][0-9]*")) {
                    parsed = Long.parseLong(id.textValue());
                } else if (id.isIntegralNumber() && id.canConvertToLong() && id.longValue() > 0) {
                    parsed = id.longValue();
                } else {
                    throw new IllegalStateException("历史OSS配置标识非法");
                }
                referenced |= parsed == configId;
            }
            return referenced;
        } catch (Exception failure) {
            throw new IllegalStateException("历史OSS快照无法解析，配置变更已拒绝");
        }
    }

    /**
     * 检查用途字典是否启用。
     *
     * @param purpose OSS用途编码
     * @return 指定用途字典已启用时返回true
     */
    public boolean purposeEnabled(String purpose) {
        return dictionaryEnabled(OssPurposeEnum.DICTIONARY_TYPE, purpose);
    }

    /**
     * 检查OSS供应商或服务选项字典是否启用。
     *
     * @param dataType 受控OSS字典类型
     * @param code     受控选项编码
     * @return 指定选项字典已启用时返回true
     */
    public boolean dictionaryEnabled(String dataType, String code) {
        return dictMapper.countEnabledDictionary(dataType, code, Boolean.TRUE) > 0;
    }

    /**
     * 检查指定配置版本的最近桶验证是否成功且为私有桶。
     *
     * @param configId 全局存储配置主键
     * @param revision 待验证的配置版本
     * @return 最近任务在指定版本验证成功且桶为私有时返回true
     */
    public boolean privateBucketVerified(long configId, long revision) {
        List<OssStorageCheckTask> tasks =
                checkTaskMapper.findLatestBucketCheck(
                        configId,
                        revision,
                        Arrays.asList(
                                OssStorageCheckOperationEnum.VERIFY_BUCKET.getCode(),
                                OssStorageCheckOperationEnum.CREATE_BUCKET.getCode()));
        if (tasks.isEmpty()) {
            return false;
        }
        OssStorageCheckTask task = tasks.get(0);
        if (!OssStorageCheckStatusEnum.SUCCEEDED.getCode().equals(task.getStatus())
                || task.getResultJson() == null) {
            return false;
        }
        try {
            JsonNode result = JSON_READER.readTree(task.getResultJson());
            return OssStorageCheckStatusEnum.SUCCEEDED
                    .getCode()
                    .equals(result.path("status").asText())
                    && result.path("bucketExists").asBoolean(false)
                    && result.path("privateBucketVerified").asBoolean(false);
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * 保存管理定义并校验版本及引用边界。
     *
     * @param value 待校验的存储配置定义
     * @param actor 可信操作主体标识
     * @return 已保存的存储配置定义
     */
    public OssStorageDefinition save(OssStorageDefinition value, String actor) {
        OssStorageConfig entity =
                new OssStorageConfig()
                        .setId(value.getId())
                        .setClientId(value.getClientId())
                        .setName(value.getName())
                        .setPurpose(value.getPurpose())
                        .setClientType(value.getClientType())
                        .setEndpoint(value.getEndpoint())
                        .setRegion(value.getRegion())
                        .setDomain(value.getDomain())
                        .setBucketName(value.getBucketName())
                        .setObjectPrefix(value.getObjectPrefix())
                        .setSecretRef(value.getSecretRef())
                        .setRevision(value.getRevision())
                        .setLocationRevision(value.getLocationRevision())
                        .setWriteEnabled(value.isWriteEnabled() ? 1 : 0)
                        .setReadEnabled(value.isReadEnabled() ? 1 : 0)
                        .setRetired(value.isRetired() ? 1 : 0)
                        .setVersion(value.getVersion())
                        .setFileFormat(OssUploadFormatCodec.encode(value.getFileFormat()));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (value.getId() == null) {
            entity.setCreatedAt(now).setCreatedBy(actor);
            if (mapper.insert(entity) != 1) {
                throw new IllegalStateException("配置保存失败");
            }
        } else if (mapper.updateConfigurationVersion(
                new OssStorageConfigUpdateBO()
                        .setFileFormat(OssUploadFormatCodec.encode(value.getFileFormat()))
                        .setName(value.getName())
                        .setClientType(value.getClientType())
                        .setEndpoint(value.getEndpoint())
                        .setRegion(value.getRegion())
                        .setDomain(value.getDomain())
                        .setBucketName(value.getBucketName())
                        .setObjectPrefix(value.getObjectPrefix())
                        .setSecretRef(value.getSecretRef())
                        .setRevision(value.getRevision())
                        .setLocationRevision(value.getLocationRevision())
                        .setWriteEnabled(entity.getWriteEnabled())
                        .setReadEnabled(entity.getReadEnabled())
                        .setRetired(entity.getRetired())
                        .setVersion(value.getVersion())
                        .setUpdatedAt(now)
                        .setActor(actor)
                        .setConfigId(value.getId())
                        .setPreviousVersion(value.getVersion()))
                != 1) {
            throw new IllegalArgumentException("配置已变化");
        }
        return definition(entity);
    }

    /**
     * 仅在版本匹配时删除尚未引用的配置。
     *
     * @param id      受控记录主键
     * @param version 调用方持有的乐观锁版本
     */
    public void delete(long id, long version) {
        if (mapper.deleteConfigurationVersion(id, version) != 1) {
            throw new IllegalArgumentException("配置已变化");
        }
    }

    /**
     * 读取服务与作用域的用途绑定。
     *
     * @param page 分页参数
     * @return 用途绑定列表
     */
    public Page<OssPurposeBindingCommand> bindings(Page<OssPurposeBindingCommand> page) {
        return purposeBindingMapper.findManagementBindings(page);
    }

    /**
     * 启用平台绑定。
     *
     * @return 结果列表，无匹配记录时为空
     */
    public List<OssPurposeBindingCommand> enabledPlatformBindings() {
        return purposeBindingMapper.findEnabledScopeBindings(OssBindingScopeEnum.PLATFORM.getCode(), 1);
    }

    /**
     * 保存用途绑定并拒绝身份或版本冲突。
     *
     * @param command 经管理面校验的变更命令
     * @param actor   可信操作主体标识
     */
    public void saveBinding(OssPurposeBindingCommand command, String actor) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (command.getId() == null) {
            purposeBindingMapper.insertBinding(
                    IdUtil.getSnowflakeNextId(),
                    command.getServiceCode(),
                    command.getScopeType(),
                    command.getScopeId(),
                    command.getPurpose(),
                    command.getConfigId(),
                    command.isEnabled() ? 1 : 0,
                    BINDING_INITIAL_REVISION,
                    BINDING_INITIAL_VERSION,
                    now,
                    actor);
        } else if (purposeBindingMapper.updateBinding(
                command.getConfigId(),
                command.isEnabled() ? 1 : 0,
                now,
                actor,
                command.getId(),
                command.getVersion(),
                command.getServiceCode(),
                command.getScopeType(),
                command.getScopeId(),
                command.getPurpose())
                != 1) {
            throw new IllegalArgumentException("绑定已变化或身份冲突");
        }
    }

    /**
     * 删除已停用且版本匹配的用途绑定。
     *
     * @param id      受控绑定主键
     * @param version 调用方持有的乐观锁版本
     * @return 被删除绑定的消费服务编码
     */
    @Override
    public String deleteBinding(long id, long version) {
        OssPurposeBindingCommand binding = purposeBindingMapper.findManagementBinding(id);
        if (binding == null) {
            throw new IllegalArgumentException("绑定不存在");
        }
        if (purposeBindingMapper.deleteDisabledBinding(id, version) != 1) {
            throw new IllegalArgumentException("绑定已变化或仍处于启用状态");
        }
        return binding.getServiceCode();
    }

    /**
     * 读取数据库分配版本与发布回读确认状态。
     *
     * @param target 受控发布目标及范围
     * @return 数据库分配版本及Nacos回读确认状态
     */
    public OssPublicationStatus publicationStatus(OssPublicationTargetDefinition target) {
        return publicationTargetMapper
                .findTargetByIdentity(target.getNamespaceId(), target.getGroupName(), target.getDataId())
                .stream()
                .findFirst()
                .map(row -> {
                    long version = row.getLastAllocatedVersion();
                    OssConfigPublication publication = version == 0
                            ? null
                            : configPublicationRepository.findVersion(row.getId(), version);
                    return new OssPublicationStatus(
                            version,
                            row.getLastVerifiedVersion(),
                            publication == null
                                    ? OssPublicationTaskStatusEnum.NO_TASK.getCode()
                                    : publication.getStatus(),
                            row.getLastVerifiedDigest());
                })
                .orElse(new OssPublicationStatus(
                        0, 0, OssPublicationTaskStatusEnum.NO_TASK.getCode(), null));
    }

    private static OssStorageDefinition definition(OssStorageConfig e) {
        return OssStorageDefinition.builder()
                .id(e.getId())
                .clientId(e.getClientId())
                .name(e.getName())
                .purpose(e.getPurpose())
                .clientType(e.getClientType())
                .endpoint(e.getEndpoint())
                .region(e.getRegion())
                .domain(e.getDomain())
                .bucketName(e.getBucketName())
                .objectPrefix(e.getObjectPrefix())
                .secretRef(e.getSecretRef())
                .revision(e.getRevision())
                .locationRevision(e.getLocationRevision())
                .writeEnabled(e.getWriteEnabled() == 1)
                .readEnabled(e.getReadEnabled() == 1)
                .retired(e.getRetired() == 1)
                .version(e.getVersion())
                .fileFormat(OssUploadFormatCodec.parse(e.getFileFormat()))
                .build();
    }
}
