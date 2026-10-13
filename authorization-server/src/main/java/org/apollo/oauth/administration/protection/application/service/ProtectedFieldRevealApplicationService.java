package org.apollo.oauth.administration.protection.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.base.result.R;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.api.protection.ProtectedFieldPurpose;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealErrorCode;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealItemResult;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseAuthRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseSubjectRepository;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.application.service.ProtectionDescriptorRegistry;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.protection.api.model.BatchTransformCommand;
import org.apollo.protection.api.model.BatchTransformItem;
import org.apollo.protection.api.model.BatchTransformResult;
import org.apollo.protection.api.model.BatchTransformResultItem;
import org.apollo.protection.sdk.DataProtectionClient;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.exception.DataProtectionClientException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 受控短生命周期受保护字段明文的领域边界。
 * 普通读取路径只使用保护投影，禁止调用本服务隐式解密。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Service
public class ProtectedFieldRevealApplicationService {

    private static final int MAX_OWNER_IDS = 50;
    private static final int MAX_FIELD_CODES = 8;
    private static final String TRUSTED_GATEWAY = "apollo-auth-server";
    private static final String ENVELOPE_PREFIX = "adp:v1:";

    private final ProtectionDescriptorRegistry descriptorRegistry;
    private final ProtectedFieldValueRepository projectionRepository;
    private final UserRepository userRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final EnterpriseAuthRepository enterpriseAuthRepository;
    private final EnterpriseSubjectRepository enterpriseSubjectRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationAttributeRepository organizationAttributeRepository;
    private final DynamicProtectedAttributeCatalog dynamicAttributeCatalog;
    private final ProtectedFieldRevealAuditRecorder auditRecorder;
    private final DataProtectionClient dataProtectionClient;
    private final String applicationId;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * ProtectedFieldRevealApplicationService构造器。
     *
     * @param descriptorRegistry              描述符注册表参数
     * @param projectionRepository            projectionRepository参数
     * @param userRepository                  用户Repository参数
     * @param enterpriseRepository            企业Repository参数
     * @param enterpriseAuthRepository        企业认证Repository参数
     * @param enterpriseSubjectRepository     企业主体Repository参数
     * @param organizationRepository          组织Repository参数
     * @param organizationAttributeRepository 组织属性Repository参数
     * @param dynamicAttributeCatalog         dynamic属性Catalog参数
     * @param auditRecorder                   审计Recorder参数
     * @param dataProtectionClient            数据Protection客户端参数
     * @param applicationId                   应用ID
     * @param currentTenantProvider           当前租户提供方参数
     */
    public ProtectedFieldRevealApplicationService(ProtectionDescriptorRegistry descriptorRegistry,
                                                  ProtectedFieldValueRepository projectionRepository,
                                                  UserRepository userRepository,
                                                  EnterpriseRepository enterpriseRepository,
                                                  EnterpriseAuthRepository enterpriseAuthRepository,
                                                  EnterpriseSubjectRepository enterpriseSubjectRepository,
                                                  OrganizationRepository organizationRepository,
                                                  OrganizationAttributeRepository organizationAttributeRepository,
                                                  DynamicProtectedAttributeCatalog dynamicAttributeCatalog,
                                                  ProtectedFieldRevealAuditRecorder auditRecorder,
                                                  DataProtectionClient dataProtectionClient,
                                                  @Value("${spring.application.name:spark-iam-server}") String applicationId,
                                                  CurrentTenantProvider currentTenantProvider) {
        this.descriptorRegistry = descriptorRegistry;
        this.projectionRepository = projectionRepository;
        this.userRepository = userRepository;
        this.enterpriseRepository = enterpriseRepository;
        this.enterpriseAuthRepository = enterpriseAuthRepository;
        this.enterpriseSubjectRepository = enterpriseSubjectRepository;
        this.organizationRepository = organizationRepository;
        this.organizationAttributeRepository = organizationAttributeRepository;
        this.dynamicAttributeCatalog = dynamicAttributeCatalog;
        this.auditRecorder = auditRecorder;
        this.dataProtectionClient = dataProtectionClient;
        this.applicationId = applicationId;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * 执行一次显式批量明文揭示，并在成功或失败阶段写入脱敏审计。
     *
     * @param command 已由门面填充调用方和租户上下文的揭示命令
     * @return 按主体和字段返回的结果
     */
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        ProtectedFieldRevealErrorCode validation = validate(command);
        if (validation != ProtectedFieldRevealErrorCode.OK) {
            return rejected(command, validation);
        }
        String currentTenant = currentTenantProvider.currentTenantId();
        if (StringUtils.isNotBlank(currentTenant) && !currentTenant.equals(command.getTenantId())) {
            return rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH);
        }

        List<Long> ownerIds = distinct(command.getOwnerIds());
        List<String> fieldCodes = distinctStrings(command.getFieldCodes());
        Map<Long, Object> owners = owners(command.getOwnerType(), ownerIds);
        if (owners.size() != ownerIds.size()) {
            return rejected(command, ProtectedFieldRevealErrorCode.OWNER_NOT_FOUND);
        }
        for (Object owner : owners.values()) {
            if (!command.getTenantId().equals(property(owner, "tenantId"))) {
                return rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH);
            }
        }
        for (String fieldCode : fieldCodes) {
            if (!descriptorRegistry.contains(command.getOwnerType(), fieldCode)
                    || !purposeAllows(command.getPurpose(), command.getOwnerType(), fieldCode)) {
                return rejected(command, ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED);
            }
        }
        List<ProtectedFieldValue> projections = projectionRepository.list(command.getTenantId(), command.getOwnerType(), ownerIds);
        Map<String, ProtectedFieldValue> projectionByKey = projections.stream().collect(Collectors.toMap(
                value -> key(value.getOwnerId(), value.getFieldCode()), value -> value, (left, right) -> left));
        Map<String, String> organizationValues = organizationValues(command.getOwnerType(), ownerIds, fieldCodes);

        for (String fieldCode : fieldCodes) {
            for (Long ownerId : ownerIds) {
                ProtectedFieldValue projection = projectionByKey.get(key(ownerId, fieldCode));
                String ciphertext = ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId), ownerId, organizationValues);
                if (projection == null || StringUtils.isBlank(projection.getMaskedValue()) || StringUtils.isBlank(projection.getEqIdx())
                        || !StringUtils.startsWith(ciphertext, ENVELOPE_PREFIX)) {
                    return rejected(command, ProtectedFieldRevealErrorCode.PROJECTION_MISSING);
                }
            }
        }

        if (!auditRecorder.record(command, "ATTEMPT", "PENDING")) {
            return rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE);
        }

        List<ProtectedFieldRevealItemResult> results = new ArrayList<>();
        try {
            for (String fieldCode : fieldCodes) {
                ProtectionDescriptor descriptor = descriptorRegistry.get(command.getOwnerType(), fieldCode);
                List<BatchTransformItem> items = new ArrayList<>();
                for (Long ownerId : ownerIds) {
                    items.add(BatchTransformItem.builder().recordId(String.valueOf(ownerId))
                            .value(ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId), ownerId, organizationValues))
                            .idempotencyKey(command.getCorrelationId() + ":" + fieldCode + ":" + ownerId).build());
                }
                BatchTransformCommand batchTransformCommand = BatchTransformCommand.builder()
                        .applicationId(applicationId).entityName(descriptor.getEntityName()).fieldName(descriptor.getFieldName())
                        .purpose(command.getPurpose().name()).reason(command.getReason()).outputMode("DECRYPT")
                        .items(items).build();
                R<BatchTransformResult> response = dataProtectionClient.batchTransform(batchTransformCommand);
                if (response == null || !response.isSuccess() || response.getResult() == null) {
                    throw new DataProtectionClientException("REMOTE", "batchTransform",
                            response == null ? null : response.getErrorCode(),
                            "data protection rejected the reveal request", null);
                }
                BatchTransformResult transformed = response.getResult();
                results.addAll(toResults(fieldCode, transformed));
            }
        } catch (RuntimeException ignored) {
            auditRecorder.record(command, "RESULT", ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE.name());
            return rejected(command, ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE);
        }
        if (!auditRecorder.record(command, "RESULT", ProtectedFieldRevealErrorCode.OK.name())) {
            return rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE);
        }
        return ProtectedFieldRevealResult.builder().items(results).build();
    }

    private ProtectedFieldRevealErrorCode validate(ProtectedFieldRevealCommand command) {
        if (command == null || !TRUSTED_GATEWAY.equals(command.getGatewayCaller()) || StringUtils.isBlank(command.getRequesterCaller())
                || StringUtils.isBlank(command.getTenantId()) || StringUtils.isBlank(command.getOwnerType())
                || command.getPurpose() == null || StringUtils.isBlank(command.getReason()) || command.getReason().trim().length() < 10
                || StringUtils.isBlank(command.getCorrelationId()) || command.getOwnerIds() == null || command.getFieldCodes() == null) {
            return ProtectedFieldRevealErrorCode.INVALID_REQUEST;
        }
        try {
            ProtectionOwnerType.fromCode(command.getOwnerType());
        } catch (RuntimeException ignored) {
            return ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED;
        }
        if (new HashSet<Long>(command.getOwnerIds()).size() > MAX_OWNER_IDS || new HashSet<String>(command.getFieldCodes()).size() > MAX_FIELD_CODES) {
            return ProtectedFieldRevealErrorCode.BATCH_LIMIT_EXCEEDED;
        }
        return ProtectedFieldRevealErrorCode.OK;
    }

    /**
     * 校验用途与字段的最小权限组合。
     *
     * <p>发送通知只允许读取可用于联系主体的字段，身份核验和合同渲染
     * 仍需经过字段目录登记；不在目录中的字段由上层字段校验拒绝。</p>
     *
     * @param purpose   明文揭示用途
     * @param ownerType 主体类型
     * @param fieldCode 保护字段编码
     * @return 是否允许该用途读取该字段
     */
    private boolean purposeAllows(ProtectedFieldPurpose purpose, String ownerType, String fieldCode) {
        if (purpose == null) {
            return false;
        }
        if (purpose != ProtectedFieldPurpose.SEND_NOTIFICATION) {
            return true;
        }
        if (ProtectionOwnerType.USER.getCode().equals(ownerType)) {
            return "PHONE".equals(fieldCode) || "EMAIL".equals(fieldCode);
        }
        if (ProtectionOwnerType.ENTERPRISE.getCode().equals(ownerType)) {
            return "LEGAL_PERSON_PHONE".equals(fieldCode) || "CONTACT_PHONE".equals(fieldCode)
                    || "CONTACT_EMAIL".equals(fieldCode);
        }
        if (ProtectionOwnerType.ENTERPRISE_AUTH.getCode().equals(ownerType)) {
            return "APPLY_USER_PHONE".equals(fieldCode);
        }
        return ProtectionOwnerType.ORGANIZATION.getCode().equals(ownerType)
                && "ORGANIZATION_CONTACT_PHONE".equals(fieldCode);
    }

    private Map<Long, Object> owners(String ownerType, Collection<Long> ids) {
        List<?> values;
        if (ProtectionOwnerType.USER.getCode().equals(ownerType)) {
            values = userRepository.listByIds(ids);
        } else if (ProtectionOwnerType.ENTERPRISE.getCode().equals(ownerType)) {
            values = enterpriseRepository.listByIds(ids);
        } else if (ProtectionOwnerType.ENTERPRISE_AUTH.getCode().equals(ownerType)) {
            values = enterpriseAuthRepository.listByIds(ids);
        } else if (ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode().equals(ownerType)) {
            values = enterpriseSubjectRepository.listByIds(ids);
        } else if (ProtectionOwnerType.ORGANIZATION.getCode().equals(ownerType)) {
            values = organizationRepository.listByIds(ids);
        } else {
            return Collections.emptyMap();
        }
        Map<Long, Object> result = new HashMap<>();
        for (Object value : values) {
            String id = property(value, "id");
            if (StringUtils.isNumeric(id)) {
                result.put(Long.valueOf(id), value);
            }
        }
        return result;
    }

    private Map<String, String> organizationValues(String ownerType, Collection<Long> ownerIds, Collection<String> fieldCodes) {
        if (!ProtectionOwnerType.ORGANIZATION.getCode().equals(ownerType)) return Collections.emptyMap();
        Set<String> physicalCodes = new HashSet<>();
        for (String fieldCode : fieldCodes) {
            DynamicProtectedAttributeMapping mapping = dynamicAttributeCatalog.findByProtectionCode(ownerType, fieldCode);
            if (mapping == null) return Collections.emptyMap();
            physicalCodes.add(mapping.getPhysicalFieldCode());
        }
        List<OrganizationAttribute> attributes = organizationAttributeRepository.list(new LambdaQueryWrapper<OrganizationAttribute>()
                .in(OrganizationAttribute::getOrganizationId, ownerIds).in(OrganizationAttribute::getFieldCode, physicalCodes));
        Map<String, String> values = new HashMap<>();
        for (OrganizationAttribute attribute : attributes) {
            DynamicProtectedAttributeMapping mapping = dynamicAttributeCatalog.findByPhysicalCode(ownerType, attribute.getFieldCode());
            if (mapping != null) values.put(key(attribute.getOrganizationId(), mapping.getFieldCode()), attribute.getFieldValue());
        }
        return values;
    }

    private String ciphertext(String ownerType, String fieldCode, Object owner, Long ownerId, Map<String, String> organizationValues) {
        if (ProtectionOwnerType.ORGANIZATION.getCode().equals(ownerType)) return organizationValues.get(key(ownerId, fieldCode));
        return property(owner, descriptorRegistry.get(ownerType, fieldCode).getFieldName());
    }

    private List<ProtectedFieldRevealItemResult> toResults(String fieldCode, BatchTransformResult transformed) {
        if (transformed == null || transformed.getItems() == null) {
            throw new IllegalStateException("empty data protection response");
        }
        List<ProtectedFieldRevealItemResult> result = new ArrayList<>();
        for (BatchTransformResultItem item : transformed.getItems()) {
            result.add(ProtectedFieldRevealItemResult.builder().ownerId(Long.valueOf(item.getRecordId())).fieldCode(fieldCode)
                    .value(item.isSuccess() ? item.getPlaintext() : null)
                    .errorCode(item.isSuccess() ? ProtectedFieldRevealErrorCode.OK : ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE).build());
        }
        return result;
    }

    private ProtectedFieldRevealResult rejected(ProtectedFieldRevealCommand command, ProtectedFieldRevealErrorCode code) {
        List<Long> ids = command == null || command.getOwnerIds() == null ? Collections.emptyList() : distinct(command.getOwnerIds());
        List<String> fields = command == null || command.getFieldCodes() == null ? Collections.emptyList() : distinctStrings(command.getFieldCodes());
        List<ProtectedFieldRevealItemResult> items = new ArrayList<>();
        for (Long id : ids)
            for (String field : fields) {
                items.add(ProtectedFieldRevealItemResult.builder().ownerId(id).fieldCode(field).errorCode(code).build());
            }
        return ProtectedFieldRevealResult.builder().items(items).build();
    }

    private static String property(Object value, String property) {
        if (value == null) return null;
        try {
            for (PropertyDescriptor descriptor : Introspector.getBeanInfo(value.getClass()).getPropertyDescriptors()) {
                if (property.equals(descriptor.getName()) && descriptor.getReadMethod() != null) {
                    Object field = descriptor.getReadMethod().invoke(value);
                    return field == null ? null : String.valueOf(field);
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }

    private static String key(Long ownerId, String fieldCode) {
        return ownerId + ":" + fieldCode;
    }

    private static List<Long> distinct(List<Long> values) {
        return new ArrayList<>(new LinkedHashSet<>(values));
    }

    private static List<String> distinctStrings(List<String> values) {
        return new ArrayList<>(new LinkedHashSet<>(values));
    }
}
