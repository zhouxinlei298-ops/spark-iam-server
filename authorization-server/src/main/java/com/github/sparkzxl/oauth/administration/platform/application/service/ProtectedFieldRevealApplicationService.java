package com.github.sparkzxl.oauth.administration.platform.application.service;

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
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectionDescriptorRegistry;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedProjectionView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealRequest;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.exception.DataProtectionClientException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 受控短生命周期受保护字段明文的领域边界。
 * 普通读取路径只使用保护投影，禁止调用本服务隐式解密。
 *
 * <p>公开入口只有 {@link #reveal}，保持 owner 无关；定向单用户等 owner 形态组合由同包
 * 组合服务消费包私有内核 {@link #doReveal} 完成，本类不按主体类型增长公开方法。</p>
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
                                                  ProtectedFieldRevealAuditRecorder auditRecorder,
                                                  @Value("${spring.application.name:spark-iam-server}") String applicationId,
                                                  CurrentTenantProvider currentTenantProvider,
                                                  RevealCallerProvider revealCallerProvider,
                                                  RevealCallerRegistry revealCallerRegistry) {
        this.descriptorRegistry = descriptorRegistry;
        this.revealOperations = revealOperations;
        this.userRepository = userRepository;
        this.enterpriseRepository = enterpriseRepository;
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
        return doReveal(command).getResult();
    }

    /**
     * 揭示内核：执行完整门面步骤并返回已加载的主体实体。
     *
     * <p>仅供同包定向组合服务复用同一次主体读取，避免为映射轮廓字段重复查询；
     * 请求级拒绝时不携带主体实体。语义与 {@link #reveal} 完全一致。</p>
     *
     * @param command 揭示命令；不含调用方与租户等自报身份字段
     * @return 含请求级错误码、已加载主体实体与揭示结果的内核执行结果
     */
    RevealExecution doReveal(ProtectedFieldRevealCommand command) {
        return doReveal(command, false);
    }

    /**
     * 揭示内核的可选存在性驱动模式：仅供缺省字段解析的定向组合使用。
     *
     * <p>{@code skipAbsentFields=true} 时，主体密文为空的字段在进入完整性校验前被跳过
     * （可选字段无值不应拖垮其余字段的揭示），命令的 fieldCodes 同步收缩为实际揭示字段，
     * 审计因此记录真实执行内容。密文存在但投影缺失仍按 PROJECTION_MISSING 失败关闭。</p>
     *
     * @param command 揭示命令；不含调用方与租户等自报身份字段
     * @param skipAbsentFields 是否跳过主体上无受保护值的字段
     * @return 含请求级错误码、已加载主体实体与揭示结果的内核执行结果
     */
    RevealExecution doReveal(ProtectedFieldRevealCommand command, boolean skipAbsentFields) {
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.CALLER_NOT_ALLOWED,
                    rejected(command, ProtectedFieldRevealErrorCode.CALLER_NOT_ALLOWED));
        }
        String tenantId = currentTenantProvider.currentTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 租户上下文缺失按不匹配处理：任何字段查询都不得在无租户限定的前提下执行。
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.TENANT_MISMATCH,
                    rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH));
        }
        ProtectedFieldRevealErrorCode validation = validate(command);
        if (validation != ProtectedFieldRevealErrorCode.OK) {
            return RevealExecution.rejected(validation, rejected(command, validation));
        }

        List<Long> ownerIds = distinct(command.getOwnerIds());
        List<String> fieldCodes = distinctStrings(command.getFieldCodes());
        Map<Long, Object> owners = owners(command.getOwnerType(), ownerIds);
        if (owners.size() != ownerIds.size()) {
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.OWNER_NOT_FOUND,
                    rejected(command, ProtectedFieldRevealErrorCode.OWNER_NOT_FOUND));
        }
        for (Object owner : owners.values()) {
            if (!tenantId.equals(property(owner, "tenantId"))) {
                return RevealExecution.rejected(ProtectedFieldRevealErrorCode.TENANT_MISMATCH,
                        rejected(command, ProtectedFieldRevealErrorCode.TENANT_MISMATCH));
            }
        }
        for (String fieldCode : fieldCodes) {
            if (!descriptorRegistry.contains(command.getOwnerType(), fieldCode)
                    || !purposeAllows(command.getPurpose(), command.getOwnerType(), fieldCode)) {
                return RevealExecution.rejected(ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED,
                        rejected(command, ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED));
            }
        }
        List<ProtectedProjectionView> projections = revealOperations.listProjections(tenantId,
                command.getOwnerType(), ownerIds);
        Map<String, ProtectedProjectionView> projectionByKey = projections.stream().collect(Collectors.toMap(
                value -> key(value.getOwnerId(), value.getFieldCode()), value -> value, (left, right) -> left));

        if (skipAbsentFields) {
            List<String> presentFieldCodes = new ArrayList<>();
            for (String fieldCode : fieldCodes) {
                for (Long ownerId : ownerIds) {
                    if (StringUtils.isNotBlank(ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId)))) {
                        presentFieldCodes.add(fieldCode);
                        break;
                    }
                }
            }
            fieldCodes = presentFieldCodes;
            command.setFieldCodes(presentFieldCodes);
        }

        for (String fieldCode : fieldCodes) {
            for (Long ownerId : ownerIds) {
                ProtectedProjectionView projection = projectionByKey.get(key(ownerId, fieldCode));
                String ciphertext = ciphertext(command.getOwnerType(), fieldCode, owners.get(ownerId));
                if (projection == null || StringUtils.isBlank(projection.getMaskedValue()) || StringUtils.isBlank(projection.getEqIdx())
                        || !StringUtils.startsWith(ciphertext, ENVELOPE_PREFIX)) {
                    return RevealExecution.rejected(ProtectedFieldRevealErrorCode.PROJECTION_MISSING,
                            rejected(command, ProtectedFieldRevealErrorCode.PROJECTION_MISSING));
                }
            }
        }

        if (!auditRecorder.record(tenantId, command, callerId, "ATTEMPT", "PENDING")) {
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE,
                    rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE));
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
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE,
                    rejected(command, ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE));
        }
        if (!auditRecorder.record(tenantId, command, callerId, "RESULT", ProtectedFieldRevealErrorCode.OK.name())) {
            return RevealExecution.rejected(ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE,
                    rejected(command, ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE));
        }
        return RevealExecution.success(owners, ProtectedFieldRevealResult.builder().items(results).build());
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
    static boolean purposeAllows(ProtectedFieldPurpose purpose, String ownerType, String fieldCode) {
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
        return false;
    }

    private Map<Long, Object> owners(String ownerType, Collection<Long> ids) {
        List<?> values;
        if (ProtectionOwnerType.USER.getCode().equals(ownerType)) {
            values = userRepository.listByIds(ids);
        } else if (ProtectionOwnerType.ENTERPRISE.getCode().equals(ownerType)) {
            values = enterpriseRepository.listByIds(ids);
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

    /**
     * 揭示内核执行结果：请求级拒绝码（成功为 null）、已加载主体实体（拒绝时为空）
     * 与揭示结果。仅供同包组合服务消费，不进入对外契约。
     */
    static final class RevealExecution {

        private final ProtectedFieldRevealErrorCode errorCode;
        private final Map<Long, Object> owners;
        private final ProtectedFieldRevealResult result;

        private RevealExecution(ProtectedFieldRevealErrorCode errorCode, Map<Long, Object> owners,
                                ProtectedFieldRevealResult result) {
            this.errorCode = errorCode;
            this.owners = owners;
            this.result = result;
        }

        static RevealExecution rejected(ProtectedFieldRevealErrorCode errorCode, ProtectedFieldRevealResult result) {
            return new RevealExecution(errorCode, Collections.emptyMap(), result);
        }

        static RevealExecution success(Map<Long, Object> owners, ProtectedFieldRevealResult result) {
            return new RevealExecution(null, owners, result);
        }

        ProtectedFieldRevealErrorCode getErrorCode() {
            return errorCode;
        }

        Map<Long, Object> getOwners() {
            return owners;
        }

        ProtectedFieldRevealResult getResult() {
            return result;
        }
    }
}
