package org.apollo.oauth.administration.identity.infrastructure.adapter;

import java.util.Collections;
import java.util.UUID;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.api.protection.ProtectedFieldPurpose;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealErrorCode;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealItemResult;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.shared.contract.identity.MfaContactFacade;
import org.apollo.oauth.sharedkernel.identity.SubjectId;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.springframework.stereotype.Component;

/**
 * 保护字段MFA联系方式Facade适配器。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@Component
public class ProtectedFieldMfaContactFacadeAdapter implements MfaContactFacade {

    private static final String GATEWAY_CALLER = "apollo-auth-server";
    private static final String REQUESTER_CALLER = "iam-mfa";
    private static final String REASON = "MFA verification code delivery";

    private final ProtectedFieldRevealApplicationService revealApplicationService;

    /**
     * ProtectedFieldMfaContactFacadeAdapter构造器。
     *
     * @param revealApplicationService 揭示应用服务参数
     */
    public ProtectedFieldMfaContactFacadeAdapter(
            ProtectedFieldRevealApplicationService revealApplicationService) {
        this.revealApplicationService = revealApplicationService;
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
        command.setGatewayCaller(GATEWAY_CALLER);
        command.setRequesterCaller(REQUESTER_CALLER);
        command.setTenantId(tenantId.getValue());
        command.setOwnerType(ProtectionOwnerType.USER.getCode());
        command.setOwnerIds(Collections.singletonList(ownerId));
        command.setFieldCodes(Collections.singletonList(fieldCode));
        command.setPurpose(ProtectedFieldPurpose.IDENTITY_VERIFICATION);
        command.setReason(REASON);
        command.setCorrelationId("mfa-" + UUID.randomUUID());

        ProtectedFieldRevealResult result = revealApplicationService.reveal(command);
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
