package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataResult;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import org.springframework.stereotype.Service;

/**
 * 定向单用户明文数据组合服务。
 *
 * <p>把「用户资料 + 明文保护字段」收敛为一次调用：字段缺省时按用途解析用户已登记保护字段，
 * 揭示复用 {@link ProtectedFieldRevealApplicationService} 的内核与全部门面步骤（调用方准入、
 * 租户派生、用途校验、投影校验、揭示审计），本服务只做编排与字段映射，不自行解密。</p>
 *
 * <p>结果为与用户契约同词表的完整资料，明文直接落在 email、phoneNumber 字段；没有逐字段
 * 结果列表，调用方只判断请求级 errorCode。请求级拒绝或任一字段解密失败时全量失败关闭，
 * 不返回轮廓与任何明文。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@Service
public class UserPlaintextDataApplicationService {

    private final ProtectedFieldRevealApplicationService revealApplicationService;
    private final ProtectionDescriptorRegistry descriptorRegistry;

    /**
     * UserPlaintextDataApplicationService构造器。
     *
     * @param revealApplicationService 批量揭示门面服务
     * @param descriptorRegistry       受保护字段描述符注册表
     */
    public UserPlaintextDataApplicationService(ProtectedFieldRevealApplicationService revealApplicationService,
                                               ProtectionDescriptorRegistry descriptorRegistry) {
        this.revealApplicationService = revealApplicationService;
        this.descriptorRegistry = descriptorRegistry;
    }

    /**
     * 执行定向单用户明文数据揭示。
     *
     * <p>成功时返回完整资料与明文联系方式；失败只返回请求级错误码，
     * 调用方无需按字段拼装或判断逐项错误。</p>
     *
     * @param command 定向揭示命令；不含调用方与租户等自报身份字段
     * @return 完整用户资料（含明文字段）或请求级错误码
     */
    public UserPlaintextDataResult revealUserData(UserPlaintextDataCommand command) {
        List<String> fieldCodes = resolveFieldCodes(command);
        if (command != null && command.getPurpose() != null && fieldCodes.isEmpty()) {
            // 该用途在字段目录下没有可读的用户保护字段，按字段不允许 fail-closed，不进入揭示。
            return rejected(command.getUserId(), ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED);
        }
        // 缺省字段按用户实际数据存在性解析：空的可选字段（如个人用户无邮箱）不参与揭示，
        // 不拖垮其余字段；显式指定的字段保持严格校验。
        boolean presenceDriven = CollectionUtils.isEmpty(command == null ? null : command.getFieldCodes());
        ProtectedFieldRevealApplicationService.RevealExecution execution =
                revealApplicationService.doReveal(toRevealCommand(command, fieldCodes), presenceDriven);
        if (execution.getErrorCode() != null) {
            return rejected(command == null ? null : command.getUserId(), execution.getErrorCode());
        }
        return toProfileResult(command, execution);
    }

    /**
     * 解析揭示字段：显式传入时去重保序；缺省时取该用途允许的用户全部已登记保护字段。
     *
     * @param command 定向揭示命令
     * @return 去重后的字段编码列表
     */
    private List<String> resolveFieldCodes(UserPlaintextDataCommand command) {
        if (command == null) {
            return Collections.emptyList();
        }
        if (CollectionUtils.isNotEmpty(command.getFieldCodes())) {
            return new ArrayList<>(new LinkedHashSet<>(command.getFieldCodes()));
        }
        LinkedHashSet<String> allowed = new LinkedHashSet<>();
        for (ProtectionDescriptor descriptor : userDescriptors()) {
            if (ProtectedFieldRevealApplicationService.purposeAllows(command.getPurpose(),
                    ProtectionOwnerType.USER.getCode(), descriptor.getFieldCode())) {
                allowed.add(descriptor.getFieldCode());
            }
        }
        return new ArrayList<>(allowed);
    }

    private Collection<ProtectionDescriptor> userDescriptors() {
        List<ProtectionDescriptor> result = new ArrayList<>();
        for (ProtectionDescriptor descriptor : descriptorRegistry.all()) {
            if (ProtectionOwnerType.USER.getCode().equals(descriptor.getOwnerType())) {
                result.add(descriptor);
            }
        }
        return result;
    }

    private ProtectedFieldRevealCommand toRevealCommand(UserPlaintextDataCommand command, List<String> fieldCodes) {
        ProtectedFieldRevealCommand revealCommand = new ProtectedFieldRevealCommand();
        revealCommand.setOwnerType(ProtectionOwnerType.USER.getCode());
        revealCommand.setOwnerIds(command == null || command.getUserId() == null
                ? null : Collections.singletonList(command.getUserId()));
        revealCommand.setFieldCodes(fieldCodes);
        revealCommand.setPurpose(command == null ? null : command.getPurpose());
        revealCommand.setReason(command == null ? null : command.getReason());
        revealCommand.setCorrelationId(command == null ? null : command.getCorrelationId());
        return revealCommand;
    }

    private UserPlaintextDataResult toProfileResult(UserPlaintextDataCommand command,
                                                    ProtectedFieldRevealApplicationService.RevealExecution execution) {
        ProtectedFieldRevealResult revealResult = execution.getResult();
        String email = null;
        String phoneNumber = null;
        if (revealResult != null && CollectionUtils.isNotEmpty(revealResult.getItems())) {
            for (ProtectedFieldRevealItemResult item : revealResult.getItems()) {
                if (item.getErrorCode() != ProtectedFieldRevealErrorCode.OK) {
                    // 任一字段解密失败即全量失败关闭：不返回轮廓，也不返回部分明文。
                    return rejected(command == null ? null : command.getUserId(),
                            ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE);
                }
                if (ProtectedFieldCode.USER_EMAIL.equals(item.getFieldCode())) {
                    email = item.getValue();
                } else if (ProtectedFieldCode.USER_PHONE.equals(item.getFieldCode())) {
                    phoneNumber = item.getValue();
                }
            }
        }
        UserPlaintextDataResult.UserPlaintextDataResultBuilder builder = UserPlaintextDataResult.builder()
                .userId(command == null ? null : command.getUserId())
                .email(email)
                .phoneNumber(phoneNumber);
        Object owner = command == null ? null : execution.getOwners().get(command.getUserId());
        if (owner instanceof User) {
            appendProfile(builder, (User) owner);
        }
        return builder.build();
    }

    private void appendProfile(UserPlaintextDataResult.UserPlaintextDataResultBuilder builder, User user) {
        builder.userCode(user.getUserCode())
                .userType(user.getUserType())
                .username(user.getUsername())
                .name(user.getName())
                .nickname(user.getNickname())
                .emailVerified(user.getEmailVerified())
                .phoneNumberVerified(user.getPhoneNumberVerified())
                .birthdate(user.getBirthdate())
                .gender(user.getGender())
                .address(user.getAddress())
                .avatar(user.getAvatar())
                .positionStatus(user.getPositionStatus())
                .status(user.getStatus());
    }

    private UserPlaintextDataResult rejected(Long userId, ProtectedFieldRevealErrorCode errorCode) {
        return UserPlaintextDataResult.builder()
                .userId(userId)
                .errorCode(errorCode)
                .build();
    }
}
