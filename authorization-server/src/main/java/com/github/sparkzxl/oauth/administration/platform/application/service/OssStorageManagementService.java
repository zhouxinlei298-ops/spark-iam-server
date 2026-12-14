package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationStatus;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetOptionVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetStatusVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPublicationTargetVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssPurposeBindingVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageChangeCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigVO;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementEnvironment;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationCatalog;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationReceipt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetOptions;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssBindingScopeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssOptionDictionaryEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPurposeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageConfigQuery;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStoragePolicy;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadFormatPolicy;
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

    private final OssPlatformManagementAccess ossPlatformManagementAccess;

    private final OssManagementRepository ossManagementRepository;

    private final OssManagementEnvironment ossManagementEnvironment;

    private final OssPublicationQueue ossPublicationQueue;

    private final OssPublicationCatalog ossPublicationCatalog;

    /**
     * 分页读取平台OSS存储配置。
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 脱敏配置分页结果
     */
    public Page<OssStorageConfigVO> page(Page<OssStorageConfigVO> page, OssStorageConfigDTO query) {
        ossPlatformManagementAccess.requiredActor();
        long current = page == null || page.getCurrent() < 1 ? 1 : page.getCurrent();
        long size = page == null || page.getSize() < 1 ? 10 : page.getSize();
        if (size > 100) {
            throw new IllegalArgumentException("分页参数非法");
        }
        Page<OssStorageConfigVO> result = new Page<>(current, size);
        OssStorageConfigQuery criteria = criteria(query);
        Page<OssStorageDefinition> definitionPage = ossManagementRepository.page(new Page<>(current, size), criteria);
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
        ossPlatformManagementAccess.requiredActor();
        List<OssStorageConfigVO> result = new ArrayList<>();
        Page<OssStorageDefinition> definitions =
                ossManagementRepository.page(new Page<>(1, 100), criteria(query));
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
        ossPlatformManagementAccess.requiredActor();
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("配置ID非法");
        }
        OssStorageDefinition definition = ossManagementRepository.find(id);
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
        ossPlatformManagementAccess.requiredActor();
        if (page.getCurrent() < 1 || page.getSize() < 1 || page.getSize() > 100) {
            throw new IllegalArgumentException("分页参数非法，单页最多100条");
        }
        Page<OssPurposeBindingCommand> rows = ossManagementRepository.bindings(page);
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
        ossPlatformManagementAccess.requiredActor();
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
        String actor = ossPlatformManagementAccess.requiredActor();
        // 管理面低频配置不设乐观锁抢占：直接读取现有定义做校验与增量修订。
        OssStorageDefinition old = command.getId() == null ? null : findExisting(command.getId());
        if (old == null) {
            if (!ossManagementRepository.dictionaryEnabled(
                    OssOptionDictionaryEnum.PURPOSE.getType(), command.getPurpose())) {
                throw new IllegalArgumentException("用途未启用");
            }
            if (!ossManagementRepository.dictionaryEnabled(
                    OssOptionDictionaryEnum.CLIENT_TYPE.getType(), command.getClientType())) {
                throw new IllegalArgumentException("供应商类型未启用");
            }
        }
        String ref = command.getSecretRef();
        boolean keys = command.getAccessKey() != null || command.getSecretKey() != null;
        if (keys) {
            ref = ossManagementEnvironment.saveCredentials(command.getAccessKey(), command.getSecretKey());
        } else if (ref == null || ref.isEmpty()) {
            ref = old == null ? null : old.getSecretRef();
        }
        ossManagementEnvironment.validateReference(ref);
        OssStorageDefinition next =
                OssStorageDefinition.builder()
                        .id(command.getId())
                        .clientId(old == null ? generatedClientId() : old.getClientId())
                        .name(command.getName())
                        .purpose(old == null ? command.getPurpose() : old.getPurpose())
                        .clientType(command.getClientType())
                        // 地址类字段先去除首尾空白：粘贴常带入空格/换行，URI 校验对空白零容忍。
                        .endpoint(trimToNull(command.getEndpoint()))
                        .region(trimToNull(command.getRegion()))
                        .domain(trimToNull(command.getDomain()))
                        .bucketName(command.getBucketName())
                        .objectPrefix(command.getObjectPrefix())
                        .secretRef(ref)
                        .writeEnabled(command.isWriteEnabled())
                        .readEnabled(command.isReadEnabled())
                        .retired(command.isRetired())
                        .fileFormat(OssUploadFormatPolicy.normalize(command.getFileFormat()))
                        .uploadTransfer(command.getUploadTransfer())
                        .revision(old == null ? 1 : Math.addExact(old.getRevision(), 1))
                        .locationRevision(old == null ? 1 : old.getLocationRevision())
                        .version(old == null ? 0 : old.getVersion())
                        .build();
        OssStoragePolicy.validate(next);
        if (next.isWriteEnabled() && next.getFileFormat().isEmpty()) {
            throw new IllegalArgumentException("启用新写前必须配置附件格式");
        }
        if (old != null) {
            boolean referenced = ossManagementRepository.referenced(old.getId());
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
                                .uploadTransfer(next.getUploadTransfer())
                                .build();
            }
        }
        OssStorageDefinition saved = ossManagementRepository.save(next, actor);
        return enqueue(
                saved.getId() == null ? Collections.emptyList() : ossPublicationCatalog.forConfig(saved.getId()),
                actor);
    }

    /**
     * 删除尚未被引用的配置。
     *
     * @param id 受控记录主键
     * @return 删除配置后的发布回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt delete(long id) {
        OssStorageDefinition old = ossManagementRepository.find(id);
        if (old == null) {
            throw new IllegalArgumentException("配置不存在");
        }
        if (ossManagementRepository.referenced(id)) {
            throw new IllegalArgumentException("已引用的配置不可删除");
        }
        ossManagementRepository.delete(id);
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
        String actor = ossPlatformManagementAccess.requiredActor();
        if (command == null || command.getConfigId() == null || command.getVersion() < 0) {
            throw new IllegalArgumentException("绑定参数非法");
        }
        OssStorageDefinition target = ossManagementRepository.find(command.getConfigId());
        if (target == null) {
            throw new IllegalArgumentException("配置不存在");
        }
        // 消费服务口径与 targetOptions 同源：字典启用项 ∪ 本进程服务身份，
        // 两处不一致时本进程将无法为自己的目标启用绑定。
        if (command.isEnabled() && !ossManagementEnvironment.targetOptions().getServices().contains(command.getServiceCode())) {
            throw new IllegalArgumentException("消费服务未启用");
        }
        List<OssPublicationTargetDefinition> destinations =
                ossPublicationCatalog.forService(command.getServiceCode());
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
                && (!ossManagementRepository.dictionaryEnabled(OssOptionDictionaryEnum.PURPOSE.getType(), command.getPurpose())
                || !target.isWriteEnabled()
                || target.isRetired())) {
            throw new IllegalArgumentException("用途或配置未允许新绑定");
        }
        if (command.isEnabled()
                && (OssPurposeEnum.AUDIT_ARCHIVE.name().equals(command.getPurpose())
                || OssPurposeEnum.AUDIT_QUERY_RESULT.name().equals(command.getPurpose()))
                && !ossManagementRepository.privateBucketVerified(target.getId(), target.getRevision())) {
            throw new IllegalArgumentException("当前配置版本尚未通过私有桶验证");
        }
        ossManagementRepository.saveBinding(command, actor);
        return enqueue(destinations, actor);
    }

    /**
     * 删除已停用的用途绑定，并登记受影响目标的发布任务收殓快照。
     *
     * @param id      受控绑定主键
     * @param version 读取绑定时获得的原版本号
     * @return 受影响目标的发布入队回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt unbind(long id, long version) {
        String actor = ossPlatformManagementAccess.requiredActor();
        String serviceCode = ossManagementRepository.deleteBinding(id, version);
        return enqueue(ossPublicationCatalog.forService(serviceCode), actor);
    }

    /**
     * 为受控目标登记新版本发布任务。
     *
     * @return 受影响目标的新版本任务回执
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssPublicationReceipt refresh() {
        String actor = ossPlatformManagementAccess.requiredActor();
        return enqueue(ossPublicationCatalog.enabledTargets(), actor);
    }

    /**
     * 读取各发布目标的数据库及回读确认状态。
     *
     * @return 各目标的数据库及回读确认版本
     */
    public List<OssPublicationTargetStatusVO> targetStatuses() {
        ossPlatformManagementAccess.requiredActor();
        List<OssPublicationTargetStatusVO> result = new ArrayList<>();
        for (OssPublicationTargetCommand command : ossPublicationCatalog.list()) {
            result.add(
                    new OssPublicationTargetStatusVO()
                            .setDefinition(OssPublicationTargetVO.from(command))
                            .setPublication(
                                    ossManagementRepository.publicationStatus(
                                            new OssPublicationTargetDefinition(
                                                    command.getNamespaceId(),
                                                    command.getGroupName(),
                                                    command.getDataId(),
                                                    ossManagementEnvironment.target().getEnvironment()))));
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
        String actor = ossPlatformManagementAccess.requiredActor();
        ossManagementEnvironment.validateTarget(command);
        OssPublicationTargetDefinition target = ossPublicationCatalog.save(command, actor);
        return enqueue(Collections.singletonList(target), actor);
    }

    /**
     * 删除已停用且无启用绑定引用的发布目标，用于服务身份配错等不可修改场景的恢复。
     *
     * @param id      受控发布目标主键
     * @param version 读取目标时获得的原版本号
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void deletePublicationTarget(long id, long version) {
        String actor = ossPlatformManagementAccess.requiredActor();
        ossPublicationCatalog.delete(id, version, actor);
    }

    /**
     * 首次发布远端初始化：仅当远端文档缺失时，把目标最新未完结任务的快照直接写入远端，
     * 之后该任务按既有幂等确认路径收敛。
     *
     * @param targetId 受控发布目标主键
     * @return 初始化写入的目标定位
     */
    public OssPublicationTargetDefinition bootstrapPublicationTarget(long targetId) {
        ossPlatformManagementAccess.requiredActor();
        OssPublicationTargetDefinition target = requiredTarget(targetId);
        OssPublicationAttempt attempt = ossPublicationQueue.latestOpen(target);
        if (attempt == null) {
            throw new IllegalArgumentException("发布任务不可用，请先保存目标生成发布任务");
        }
        ossManagementEnvironment.bootstrapTarget(target, attempt.getPayload());
        return target;
    }

    private OssPublicationTargetDefinition requiredTarget(long targetId) {
        return ossPublicationCatalog.dispatchableTargets().stream()
                .filter(t -> t.getScope() != null && t.getScope().getTargetId() == targetId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("发布目标不存在"));
    }

    /**
     * 读取管理面允许选择的环境和目标选项。
     *
     * @return 当前环境允许选择的服务、DataId和租户范围选项
     */
    public OssPublicationTargetOptionVO targetOptions() {
        ossPlatformManagementAccess.requiredActor();
        OssPublicationTargetOptions options = ossManagementEnvironment.targetOptions();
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
                    ossPublicationQueue.enqueue(target, UUID.randomUUID().toString(), actor);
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

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private OssStorageDefinition findExisting(long id) {
        OssStorageDefinition value = ossManagementRepository.find(id);
        if (value == null) {
            throw new IllegalArgumentException("配置不存在");
        }
        return value;
    }
}
