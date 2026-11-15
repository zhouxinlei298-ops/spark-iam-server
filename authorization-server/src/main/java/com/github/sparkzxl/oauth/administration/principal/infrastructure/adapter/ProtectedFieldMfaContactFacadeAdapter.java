package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.UUID;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealApplicationService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.MfaContactFacade;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.springframework.stereotype.Component;

/**
 * 保护字段MFA联系方式Facade适配器。
 *
 * <p>本适配器是宿主的进程内可信调用方：不再冒充任何网关名，也不写自报身份字段。调用服务前用
 * {@link RequestContextScope#runAsTenant(String, java.util.function.Supplier)} 显式绑定 MFA 流程的租户，
 * 使服务端派生出的租户与主体一致；调用结束恢复进入前的上下文。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@Component
public class ProtectedFieldMfaContactFacadeAdapter implements MfaContactFacade {

    private static final String REASON = "MFA verification code delivery";

    private final ProtectedFieldRevealApplicationService revealApplicationService;
    private final RequestContextScope requestContextScope;

    /**
     * ProtectedFieldMfaContactFacadeAdapter构造器。
     *
     * @param revealApplicationService 揭示应用服务参数
     * @param requestContextScope      请求上下文写入端口
     */
    public ProtectedFieldMfaContactFacadeAdapter(
            ProtectedFieldRevealApplicationService revealApplicationService,
            RequestContextScope requestContextScope) {
        this.revealApplicationService = revealApplicationService;
        this.requestContextScope = requestContextScope;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String revealPhoneNumber(TenantId tenantId, SubjectId subjectId) {
        return reveal(tenantId, subjectId, ProtectedFieldCode.USER_PHONE);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String revealEmail(TenantId tenantId, SubjectId subjectId) {
        return reveal(tenantId, subjectId, ProtectedFieldCode.USER_EMAIL);
    }

    private String reveal(TenantId tenantId, SubjectId subjectId, String fieldCode) {
        if (tenantId == null || subjectId == null || !StringUtils.isNumeric(subjectId.getValue())) {
            throw new IllegalArgumentException("MFA contact owner is invalid");
        }
        Long ownerId = Long.valueOf(subjectId.getValue());
        ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
        command.setOwnerType(ProtectionOwnerType.USER.getCode());
        command.setOwnerIds(Collections.singletonList(ownerId));
        command.setFieldCodes(Collections.singletonList(fieldCode));
        command.setPurpose(ProtectedFieldPurpose.IDENTITY_VERIFICATION);
        command.setReason(REASON);
        command.setCorrelationId("mfa-" + UUID.randomUUID());

        // 进程内调用：调用方由服务端派生为保留标识，租户由本适配器显式绑定为 MFA 流程的租户。
        ProtectedFieldRevealResult result = requestContextScope.runAsTenant(
                tenantId.getValue(), () -> revealApplicationService.reveal(command));
        if (result == null || CollectionUtils.isEmpty(result.getItems())) {
            throw new IllegalStateException("MFA contact reveal returned no result");
        }
        for (ProtectedFieldRevealItemResult item : result.getItems()) {
            if (ownerId.equals(item.getOwnerId()) && fieldCode.equals(item.getFieldCode())) {
                if (item.getErrorCode() == ProtectedFieldRevealErrorCode.OK && StringUtils.isNotBlank(item.getValue())) {
                    return item.getValue();
                }
                break;
            }
        }
        throw new IllegalStateException("MFA contact reveal was rejected");
    }
}
