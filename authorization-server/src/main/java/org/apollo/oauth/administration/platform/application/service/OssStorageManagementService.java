package org.apollo.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.platform.application.model.OssPublicationStatus;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetCommand;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetOptionVO;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetReceipt;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetStatusVO;
import org.apollo.oauth.administration.platform.application.model.OssPublicationTargetVO;
import org.apollo.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import org.apollo.oauth.administration.platform.application.model.OssPurposeBindingVO;
import org.apollo.oauth.administration.platform.application.model.OssStorageChangeCommand;
import org.apollo.oauth.administration.platform.application.model.OssStorageConfigDTO;
import org.apollo.oauth.administration.platform.application.model.OssStorageConfigVO;
import org.apollo.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import org.apollo.oauth.administration.platform.application.port.oss.OssManagementRepository;
import org.apollo.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationCatalog;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import org.apollo.oauth.administration.platform.application.port.oss.OssPublicationTargetOptions;
import org.apollo.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import org.apollo.oauth.administration.platform.domain.model.oss.OssOptionDictionaryEnum;
import org.apollo.oauth.administration.platform.domain.model.oss.OssPurposeEnum;
import org.apollo.oauth.administration.platform.domain.model.oss.OssStorageConfigQuery;
import org.apollo.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import org.apollo.oauth.administration.platform.domain.model.oss.OssStoragePolicy;
import org.apollo.oauth.administration.platform.domain.model.oss.OssUploadFormatPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 配置、绑定及手动刷新共用事务发布队列；管理面读取数据库。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Service
@RequiredArgsConstructor
public class OssStorageManagementService {

    private final OssPlatformManagementAccess access;

    private final OssManagementRepository repository;

    private final OssManagementEnvironment environment;

    private final OssPublicationQueue publications;

    private final OssPublicationCatalog catalog;

    /**
     * 分页读取平台OSS存储配置。
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 脱敏配置分页结果
     */
    public Page<OssStorageConfigVO> page(Page<OssStorageConfigVO> page, OssStorageConfigDTO query) {
        access.requiredActor();
        long current = page == null || page.getCurrent() < 1 ? 1 : page.getCurrent();
        long size = page == null || page.getSize() < 1 ? 10 : page.getSize();
        if (size > 100) {
            throw new IllegalArgumentException("分页参数非法");
        }
        Page<OssStorageConfigVO> result = new Page<>(current, size);
        OssStorageConfigQuery criteria = criteria(query);
        Page<OssStorageDefinition> definitionPage = repository.page(new Page<>(current, size), criteria);
        result.setTotal(definitionPage.getTotal());
        List<OssStorageConfigVO> records = new ArrayList<>();
        for (OssStorageDefinition definition : definitionPage.getRecords()) {
            records.add(OssStorageConfigVO.from(definition));
        }
        result.setRecords(records);
        return result;
    }

    /**
     * 读取平台OSS存储配置列表。
     *
     * @param query 查询条件
     * @return 脱敏配置列表
     */
    public List<OssStorageConfigVO> list(OssStorageConfigDTO query) {
        access.requiredActor();
        List<OssStorageConfigVO> result = new ArrayList<>();
        Page<OssStorageDefinition> definitions =
                repository.page(new Page<>(1, 100), criteria(query));
        for (OssStorageDefinition definition : definitions.getRecords()) {
            result.add(OssStorageConfigVO.from(definition));
        }
        return result;
    }

    /**
     * 按主键读取平台OSS存储配置。
     *
     * @param id 全局存储配置主键
     * @return 脱敏配置详情
     */
    public OssStorageConfigVO getById(Long id) {
        access.requiredActor();
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("配置ID非法");
        }
        OssStorageDefinition definition = repository.find(id);
        if (definition == null) {
            throw new IllegalArgumentException("配置不存在");
        }
        return OssStorageConfigVO.from(definition);
    }

    /**
     * 分页读取服务与作用域的用途绑定。
     *
     * @param page 管理分页参数
     * @return 用途绑定分页
     */
    public Page<OssPurposeBindingVO> bindings(Page<OssPurposeBindingCommand> page) {
        access.requiredActor();
        if (page.getCurrent() < 1 || page.getSize() < 1 || page.getSize() > 100) {
            throw new IllegalArgumentException("分页参数非法，单页最多100条");
        }
        Page<OssPurposeBindingCommand> rows = repository.bindings(page);
        Page<OssPurposeBindingVO> result = new Page<>(rows.getCurrent(), rows.getSize(), rows.getTotal());
        List<OssPurposeBindingVO> records = new ArrayList<>();
        for (OssPurposeBindingCommand command : rows.getRecords()) {
            records.add(OssPurposeBindingVO.from(command));
        }
        result.setRecords(records);
        return result;
    }

    /**
     * 读取数据库分配版本与发布回读确认状态。
     *
     * @return 数据库分配版本及Nacos回读确认状态
     */
    public OssPublicationStatus publicationStatus() {
        access.requiredActor();
        return new OssPublicationStatus(0, 0, "PER_TARGET", null);
    }

    /**
     * 保存管理定义并校验版本及引用边界。
     *
     * @param command 经管理面校验的变更命令
     * @return 已保存配置及各目标发布回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt save(OssStorageChangeCommand command) {
        String actor = access.requiredActor();
        OssStorageDefinition old = command.getId() == null ? null : required(command.getId());
        if (old != null && old.getVersion() != command.getVersion()) {
            throw new IllegalArgumentException("配置已变化，请刷新");
        }
        if (old == null) {
            if (!repository.dictionaryEnabled(
                    OssOptionDictionaryEnum.PURPOSE.getType(), command.getPurpose())) {
                throw new IllegalArgumentException("用途未启用");
            }
            if (!repository.dictionaryEnabled(
                    OssOptionDictionaryEnum.CLIENT_TYPE.getType(), command.getClientType())) {
                throw new IllegalArgumentException("供应商类型未启用");
            }
        }
        String ref = command.getSecretRef();
        boolean keys = command.getAccessKey() != null || command.getSecretKey() != null;
        if (keys) {
            ref = environment.saveCredentials(command.getAccessKey(), command.getSecretKey());
        } else if (ref == null || ref.isEmpty()) {
            ref = old == null ? null : old.getSecretRef();
        }
        environment.validateReference(ref);
        OssStorageDefinition next =
                OssStorageDefinition.builder()
                        .id(command.getId())
                        .clientId(old == null ? generatedClientId() : old.getClientId())
                        .name(command.getName())
                        .purpose(old == null ? command.getPurpose() : old.getPurpose())
                        .clientType(command.getClientType())
                        .endpoint(command.getEndpoint())
                        .region(command.getRegion())
                        .domain(command.getDomain())
                        .bucketName(command.getBucketName())
                        .objectPrefix(command.getObjectPrefix())
                        .secretRef(ref)
                        .writeEnabled(command.isWriteEnabled())
                        .readEnabled(command.isReadEnabled())
                        .retired(command.isRetired())
                        .fileFormat(OssUploadFormatPolicy.normalize(command.getFileFormat()))
                        .revision(old == null ? 1 : Math.addExact(old.getRevision(), 1))
                        .locationRevision(old == null ? 1 : old.getLocationRevision())
                        .version(old == null ? 0 : Math.addExact(old.getVersion(), 1))
                        .build();
        OssStoragePolicy.validate(next);
        if (next.isWriteEnabled() && next.getFileFormat().isEmpty()) {
            throw new IllegalArgumentException("启用新写前必须配置附件格式");
        }
        if (old != null) {
            boolean referenced = repository.referenced(old.getId());
            OssStoragePolicy.assertUpdate(old, next, referenced);
            if (OssStoragePolicy.locationChanged(old, next)) {
                next =
                        OssStorageDefinition.builder()
                                .id(next.getId())
                                .clientId(next.getClientId())
                                .name(next.getName())
                                .purpose(next.getPurpose())
                                .clientType(next.getClientType())
                                .endpoint(next.getEndpoint())
                                .region(next.getRegion())
                                .domain(next.getDomain())
                                .bucketName(next.getBucketName())
                                .objectPrefix(next.getObjectPrefix())
                                .secretRef(next.getSecretRef())
                                .writeEnabled(next.isWriteEnabled())
                                .readEnabled(next.isReadEnabled())
                                .retired(next.isRetired())
                                .revision(next.getRevision())
                                .locationRevision(Math.addExact(old.getLocationRevision(), 1))
                                .version(next.getVersion())
                                .fileFormat(next.getFileFormat())
                                .build();
            }
        }
        OssStorageDefinition saved = repository.save(next, actor);
        return enqueue(
                saved.getId() == null ? Collections.emptyList() : catalog.forConfig(saved.getId()),
                actor);
    }

    /**
     * 仅在版本匹配时删除尚未引用的配置。
     *
     * @param id      受控记录主键
     * @param version 调用方持有的乐观锁版本
     * @return 删除配置后的发布回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt delete(long id, long version) {
        String actor = access.requiredActor();
        OssStorageDefinition old = required(id);
        if (old.getVersion() != version || repository.referenced(id)) {
            throw new IllegalArgumentException("已引用或已变化的配置不可删除");
        }
        repository.delete(id, version);
        return OssPublicationReceipt.batch(Collections.emptyList());
    }

    /**
     * 保存用途绑定，并在同一事务中登记受影响目标的发布任务。
     *
     * @param command 经管理面校验的变更命令
     * @return 已保存绑定对应的发布回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt bind(OssPurposeBindingCommand command) {
        String actor = access.requiredActor();
        if (command == null || command.getConfigId() == null || command.getVersion() < 0) {
            throw new IllegalArgumentException("绑定参数非法");
        }
        OssStorageDefinition target = required(command.getConfigId());
        if (command.isEnabled()
                && !repository.dictionaryEnabled(
                OssOptionDictionaryEnum.SERVICE.getType(), command.getServiceCode())) {
            throw new IllegalArgumentException("消费服务未启用");
        }
        List<OssPublicationTargetDefinition> destinations =
                catalog.forService(command.getServiceCode());
        if (command.isEnabled()
                && destinations.stream()
                .noneMatch(
                        t ->
                                t.getScope().getConfigIds().contains(command.getConfigId())
                                        && (OssBindingScopeEnum.PLATFORM
                                        .getCode()
                                        .equals(command.getScopeType())
                                        || t.getScope()
                                        .acceptsTenant(
                                                command.getScopeId())))) {
            throw new IllegalArgumentException("消费服务缺少配置挂载或租户范围");
        }
        if (!(OssBindingScopeEnum.PLATFORM.getCode().equals(command.getScopeType())
                && OssBindingScopeEnum.PLATFORM.getCode().equals(command.getScopeId()))
                && !(OssBindingScopeEnum.TENANT.getCode().equals(command.getScopeType())
                && command.getScopeId() != null
                && command.getScopeId().matches("[A-Za-z0-9_.-]{1,64}"))) {
            throw new IllegalArgumentException("绑定作用域非法");
        }
        if (!target.getPurpose().equals(command.getPurpose())) {
            throw new IllegalArgumentException("用途不匹配");
        }
        if (command.isEnabled()
                && (!repository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), command.getPurpose())
                || !target.isWriteEnabled()
                || target.isRetired())) {
            throw new IllegalArgumentException("用途或配置未允许新绑定");
        }
        if (command.isEnabled()
                && (OssPurposeEnum.AUDIT_ARCHIVE.name().equals(command.getPurpose())
                || OssPurposeEnum.AUDIT_QUERY_RESULT.name().equals(command.getPurpose()))
                && !repository.privateBucketVerified(target.getId(), target.getRevision())) {
            throw new IllegalArgumentException("当前配置版本尚未通过私有桶验证");
        }
        repository.saveBinding(command, actor);
        return enqueue(destinations, actor);
    }

    /**
     * 为受控目标登记新版本发布任务。
     *
     * @return 受影响目标的新版本任务回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt refresh() {
        String actor = access.requiredActor();
        return enqueue(catalog.enabledTargets(), actor);
    }

    /**
     * 读取各发布目标的数据库及回读确认状态。
     *
     * @return 各目标的数据库及回读确认版本
     */
    public List<OssPublicationTargetStatusVO> targetStatuses() {
        access.requiredActor();
        List<OssPublicationTargetStatusVO> result = new ArrayList<>();
        for (OssPublicationTargetCommand command : catalog.list()) {
            result.add(
                    new OssPublicationTargetStatusVO()
                            .setDefinition(OssPublicationTargetVO.from(command))
                            .setPublication(
                                    repository.publicationStatus(
                                            new OssPublicationTargetDefinition(
                                                    command.getNamespaceId(),
                                                    command.getGroupName(),
                                                    command.getDataId(),
                                                    environment.target().getEnvironment()))));
        }
        return result;
    }

    /**
     * 保存目标、租户范围与挂载，并登记发布任务。
     *
     * @param command 经管理面校验的变更命令
     * @return 已保存目标及其发布任务回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt savePublicationTarget(OssPublicationTargetCommand command) {
        String actor = access.requiredActor();
        environment.validateTarget(command);
        OssPublicationTargetDefinition target = catalog.save(command, actor);
        return enqueue(Collections.singletonList(target), actor);
    }

    /**
     * 读取管理面允许选择的环境和目标选项。
     *
     * @return 当前环境允许选择的服务、DataId和租户范围选项
     */
    public OssPublicationTargetOptionVO targetOptions() {
        access.requiredActor();
        OssPublicationTargetOptions options = environment.targetOptions();
        return new OssPublicationTargetOptionVO()
                .setNamespaces(new ArrayList<>(options.getNamespaces()))
                .setGroups(new ArrayList<>(options.getGroups()))
                .setServices(new ArrayList<>(options.getServices()))
                .setTenants(new ArrayList<>(options.getTenants()));
    }

    private OssStorageConfigQuery criteria(OssStorageConfigDTO request) {
        OssStorageConfigQuery query = new OssStorageConfigQuery();
        if (request == null) {
            return query;
        }
        query.setName(blankToNull(request.getName()));
        query.setClientId(blankToNull(request.getClientId()));
        query.setPurpose(blankToNull(request.getPurpose()));
        query.setClientType(blankToNull(request.getClientType()));
        return query;
    }

    private String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String generatedClientId() {
        return "oss-" + UUID.randomUUID().toString().replace("-", "");
    }

    private OssPublicationReceipt enqueue(
            List<OssPublicationTargetDefinition> definitions, String actor) {
        List<OssPublicationTargetReceipt> result = new ArrayList<>();
        for (OssPublicationTargetDefinition target : definitions) {
            OssPublicationReceipt receipt =
                    publications.enqueue(target, UUID.randomUUID().toString(), actor);
            result.add(
                    new OssPublicationTargetReceipt(
                            target.getScope().getTargetId(),
                            target.getDataId(),
                            target.getGroupName(),
                            receipt.getTaskId(),
                            receipt.getPublicationVersion(),
                            receipt.getPublicationStatus()));
        }
        return OssPublicationReceipt.batch(result);
    }

    private OssStorageDefinition required(long id) {
        OssStorageDefinition value = repository.claimVersion(id);
        if (value == null) {
            throw new IllegalArgumentException("配置不存在");
        }
        return value;
    }
}
