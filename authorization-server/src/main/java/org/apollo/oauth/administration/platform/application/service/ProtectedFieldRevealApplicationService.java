package org.apollo.oauth.administration.platform.application.service;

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
import org.apollo.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.domain.repository.EnterpriseAuthRepository;
import org.apollo.oauth.administration.principal.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.principal.domain.repository.EnterpriseSubjectRepository;
import org.apollo.oauth.administration.platform.application.port.RevealCallerProvider;
import org.apollo.oauth.administration.platform.application.port.RevealCallerRegistry;
import org.apollo.oauth.administration.platform.application.service.ProtectionDescriptorRegistry;
import org.apollo.oauth.administration.platform.domain.model.ProtectionOwnerType;
import org.apollo.oauth.protection.read.application.ProtectedFieldRevealOperations;
import org.apollo.oauth.protection.read.model.ProtectedProjectionView;
import org.apollo.oauth.protection.read.model.ProtectedRevealItemCommand;
import org.apollo.oauth.protection.read.model.ProtectedRevealItemOutcome;
import org.apollo.oauth.protection.read.model.ProtectedRevealRequest;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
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
    private static final String ENVELOPE_PREFIX = "adp:v1:";

    private final ProtectionDescriptorRegistry descriptorRegistry;
    private final ProtectedFieldRevealOperations revealOperations;
    private final UserRepository userRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final EnterpriseAuthRepository enterpriseAuthRepository;
    private final EnterpriseSubjectRepository enterpriseSubjectRepository;
    private final ProtectedFieldRevealAuditRecorder auditRecorder;
    private final String applicationId;
    private final CurrentTenantProvider currentTenantProvider;
    private final RevealCallerProvider revealCallerProvider;
    private final RevealCallerRegistry revealCallerRegistry;

    /**
     * ProtectedFieldRevealApplicationService构造器。
     *
     * @param descriptorRegistry              描述符注册表参数
     * @param revealOperations                保护揭示端口参数
     * @param userRepository                  用户Repository参数
     * @param enterpriseRepository            企业Repository参数
     * @param enterpriseAuthRepository        企业认证Repository参数
     * @param enterpriseSubjectRepository     企业主体Repository参数
     * @param auditRecorder                   审计Recorder参数
     * @param applicationId                   应用ID
     * @param currentTenantProvider           当前租户提供方参数
     * @param revealCallerProvider            揭示调用方读取端口
     * @param revealCallerRegistry            揭示调用方登记表端口
     */
    public ProtectedFieldRevealApplicationService(ProtectionDescriptorRegistry descriptorRegistry,
                                                  ProtectedFieldRevealOperations revealOperations,
                                                  UserRepository userRepository,
                                                  EnterpriseRepository enterpriseRepository,
                                                  EnterpriseAuthRepository enterpriseAuthRepository,
                                                  EnterpriseSubjectRepository enterpriseSubjectRepository,
                                                  ProtectedFieldRevealAuditRecorder auditRecorder,
                                                  @Value("${spring.application.name:spark-iam-server}") String applicationId,
                                                  CurrentTenantProvider currentTenantProvider,
                                                  RevealCallerProvider revealCallerProvider,
                                                  RevealCallerRegistry revealCallerRegistry) {
        this.descriptorRegistry = descriptorRegistry;
        this.revealOperations = revealOperations;
        this.userRepository = userRepository;
        this.enterpriseRepository = enterpriseRepository;
        this.enterpriseAuthRepository = enterpriseAuthRepository;
        this.enterpriseSubjectRepository = enterpriseSubjectRepository;
        this.auditRecorder = auditRecorder;
        this.applicationId = applicationId;
        this.currentTenantProvider = currentTenantProvider;
        this.revealCallerProvider = revealCallerProvider;
        this.revealCallerRegistry = revealCallerRegistry;
    }

    /**
     * 执行一次显式批量明文揭示，并在成功或失败阶段写入脱敏审计。
     *
     * <p>调用方身份与租户都由服务端派生：调用方取传输层派生的已登记标识，租户取服务端请求上下文；
     * 两者缺失或未登记一律 fail-closed，不下发未限定租户的查询。</p>
     *
     * @param command 揭示命令；不含调用方与租户等自报身份字段
     * @return 按主体和字段返回的结果
     */
    public ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command) {
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            return rejected(command, ProtectedFieldRevealErrorCode.CALLER_NOT_ALLOWED);
        }
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 租户上下文缺失按不匹配处理：任何字段查询都不得在无租户限定的前提下执行。
            return rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH);
        }
        ProtectedFieldRevealErrorCode validation = validate(command);
        if (validation != ProtectedFieldRevealErrorCode.OK) {
            return rejected(command, validation);
        }

        List<Long> ownerIds = distinct(command.getOwnerIds());
        List<String> fieldCodes = distinctStrings(command.getFieldCodes());
        Map<Long, Object> owners = owners(command.getOwnerType(), ownerIds);
        if (owners.size() != ownerIds.size()) {
            return rejected(command, ProtectedFieldRevealErrorCode.OWNER_NOT_FOUND);
        }
        for (Object owner : owners.values()) {
            if (!tenantId.equals(property(owner, "tenantId"))) {
                return rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH);
            }
        }
        for (String fieldCode : fieldCodes) {
            if (!descriptorRegistry.contains(command.getOwnerType(), fieldCode)
                    || !purposeAllows(command.getPurpose(), command.getOwnerType(), fieldCode)) {
                return rejected(command, ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED);
            }
        }
        List<ProtectedProjectionView> projections = revealOperations.listProjections(tenantId,
                command.getOwnerType(), ownerIds);
        Map<String, ProtectedProjectionView> projectionByKey = projections.stream().collect(Collectors.toMap(
                value -> key(value.getOwnerId(), value.getFieldCode()), value -> value, (left, right) -> left));

        for (String fieldCode : fieldCodes) {
            for (Long ownerId : ownerIds) {
                ProtectedProjectionView projection = projectionByKey.get(key(ownerId, fieldCode));
                String ciphertext = ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId));
                if (projection == null || StringUtils.isBlank(projection.getMaskedValue()) || StringUtils.isBlank(projection.getEqIdx())
                        || !StringUtils.startsWith(ciphertext, ENVELOPE_PREFIX)) {
                    return rejected(command, ProtectedFieldRevealErrorCode.PROJECTION_MISSING);
                }
            }
        }

        if (!auditRecorder.record(tenantId, command, callerId, "ATTEMPT", "PENDING")) {
            return rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE);
        }

        List<ProtectedFieldRevealItemResult> results = new ArrayList<>();
        try {
            for (String fieldCode : fieldCodes) {
                ProtectionDescriptor descriptor = descriptorRegistry.get(command.getOwnerType(), fieldCode);
                List<ProtectedRevealItemCommand> items = new ArrayList<>();
                for (Long ownerId : ownerIds) {
                    items.add(new ProtectedRevealItemCommand(String.valueOf(ownerId),
                            ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId)),
                            command.getCorrelationId() + ":" + fieldCode + ":" + ownerId));
                }
                ProtectedRevealRequest revealRequest = new ProtectedRevealRequest(applicationId,
                        descriptor.getEntityName(), descriptor.getFieldName(), command.getPurpose().name(),
                        command.getReason(), "DECRYPT", items);
                List<ProtectedRevealItemOutcome> outcomes = revealOperations.decrypt(revealRequest);
                results.addAll(toResults(fieldCode, ownerIds, outcomes));
            }
        } catch (RuntimeException ignored) {
            auditRecorder.record(tenantId, command, callerId, "RESULT",
                    ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE.name());
            return rejected(command, ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE);
        }
        if (!auditRecorder.record(tenantId, command, callerId, "RESULT", ProtectedFieldRevealErrorCode.OK.name())) {
            return rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE);
        }
        return ProtectedFieldRevealResult.builder().items(results).build();
    }

    private ProtectedFieldRevealErrorCode validate(ProtectedFieldRevealCommand command) {
        if (command == null || StringUtils.isBlank(command.getOwnerType())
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
        return false;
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

    private String ciphertext(String ownerType, String fieldCode, Object owner) {
        return property(owner, descriptorRegistry.get(ownerType, fieldCode).getFieldName());
    }

    private List<ProtectedFieldRevealItemResult> toResults(String fieldCode, List<Long> ownerIds,
                                                           List<ProtectedRevealItemOutcome> outcomes) {
        if (outcomes == null || outcomes.size() != ownerIds.size()) {
            throw new IllegalStateException("incomplete data protection response");
        }
        List<ProtectedFieldRevealItemResult> result = new ArrayList<>();
        for (int index = 0; index < outcomes.size(); index++) {
            ProtectedRevealItemOutcome item = outcomes.get(index);
            Long ownerId = ownerIds.get(index);
            if (item == null || !String.valueOf(ownerId).equals(item.getRecordId())) {
                throw new IllegalStateException("misaligned data protection response");
            }
            result.add(ProtectedFieldRevealItemResult.builder().ownerId(ownerId).fieldCode(fieldCode)
                    .value(item.isSuccess() ? item.getPlaintext() : null)
                    .errorCode(item.isSuccess() ? ProtectedFieldRevealErrorCode.OK
                            : ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE).build());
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
