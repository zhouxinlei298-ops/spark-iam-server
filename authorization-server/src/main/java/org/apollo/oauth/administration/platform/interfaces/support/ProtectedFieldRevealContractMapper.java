package org.apollo.oauth.administration.platform.interfaces.support;

import java.util.ArrayList;
import java.util.stream.Collectors;

/**
 * 显式隔离 SDK 与应用模型，保留 null 和逐项失败，不记录明文。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
public final class ProtectedFieldRevealContractMapper {
    private ProtectedFieldRevealContractMapper() { }

    public static org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealCommand toApplication(org.apollo.integration.admin.api.platform.protection.command.ProtectedFieldRevealCommand value) {
        if (value == null) { return null; }
        org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealCommand result = new org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealCommand();
        result.setOwnerType(value.getOwnerType());
        result.setOwnerIds(value.getOwnerIds() == null ? null : new ArrayList<>(value.getOwnerIds()));
        result.setFieldCodes(value.getFieldCodes() == null ? null : new ArrayList<>(value.getFieldCodes()));
        result.setPurpose(value.getPurpose() == null ? null : org.apollo.oauth.administration.platform.application.model.ProtectedFieldPurpose.valueOf(value.getPurpose().name()));
        result.setReason(value.getReason());
        result.setCorrelationId(value.getCorrelationId());
        return result;
    }

    public static org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery toApplication(org.apollo.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery value) {
        if (value == null) { return null; }
        org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery result = new org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery();
        result.setCurrent(value.getCurrent());
        result.setSize(value.getSize());
        result.setTenantId(value.getTenantId());
        result.setGatewayCaller(value.getGatewayCaller());
        result.setRequesterCaller(value.getRequesterCaller());
        result.setOwnerType(value.getOwnerType());
        result.setFieldCode(value.getFieldCode());
        result.setPurpose(value.getPurpose());
        result.setResultCode(value.getResultCode());
        result.setStage(value.getStage());
        result.setCorrelationId(value.getCorrelationId());
        result.setStartTime(value.getStartTime());
        result.setEndTime(value.getEndTime());
        return result;
    }

    public static org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealItemResult toContract(org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult value) {
        if (value == null) { return null; }
        org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealItemResult.ProtectedFieldRevealItemResultBuilder builder = org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealItemResult.builder();
        builder.ownerId(value.getOwnerId());
        builder.fieldCode(value.getFieldCode());
        builder.value(value.getValue());
        builder.errorCode(value.getErrorCode() == null ? null : org.apollo.integration.admin.api.platform.protection.ProtectedFieldRevealErrorCode.valueOf(value.getErrorCode().name()));
        return builder.build();
    }

    public static org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult toContract(org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealResult value) {
        if (value == null) { return null; }
        org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult.ProtectedFieldRevealResultBuilder builder = org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult.builder();
        builder.items(value.getItems() == null ? null : value.getItems().stream().map(ProtectedFieldRevealContractMapper::toContract).collect(Collectors.toList()));
        return builder.build();
    }

    public static org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult toContract(org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult value) {
        if (value == null) { return null; }
        org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult.ProtectedFieldRevealAuditResultBuilder builder = org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult.builder();
        builder.id(value.getId());
        builder.tenantId(value.getTenantId());
        builder.gatewayCaller(value.getGatewayCaller());
        builder.requesterCaller(value.getRequesterCaller());
        builder.ownerType(value.getOwnerType());
        builder.ownerCount(value.getOwnerCount());
        builder.fieldCodes(value.getFieldCodes() == null ? null : new ArrayList<>(value.getFieldCodes()));
        builder.purpose(value.getPurpose());
        builder.reasonHash(value.getReasonHash());
        builder.correlationId(value.getCorrelationId());
        builder.resultCode(value.getResultCode());
        builder.stage(value.getStage());
        builder.createdAt(value.getCreatedAt());
        return builder.build();
    }

    public static org.apollo.oauth.administration.platform.application.model.UserPlaintextDataCommand toApplication(org.apollo.integration.admin.api.platform.protection.command.UserPlaintextDataCommand value) {
        if (value == null) { return null; }
        org.apollo.oauth.administration.platform.application.model.UserPlaintextDataCommand result = new org.apollo.oauth.administration.platform.application.model.UserPlaintextDataCommand();
        result.setUserId(value.getUserId());
        result.setFieldCodes(value.getFieldCodes() == null ? null : new ArrayList<>(value.getFieldCodes()));
        result.setPurpose(value.getPurpose() == null ? null : org.apollo.oauth.administration.platform.application.model.ProtectedFieldPurpose.valueOf(value.getPurpose().name()));
        result.setReason(value.getReason());
        result.setCorrelationId(value.getCorrelationId());
        return result;
    }

    public static org.apollo.integration.admin.api.platform.protection.result.UserPlaintextDataResult toContract(org.apollo.oauth.administration.platform.application.model.UserPlaintextDataResult value) {
        if (value == null) { return null; }
        org.apollo.integration.admin.api.platform.protection.result.UserPlaintextDataResult.UserPlaintextDataResultBuilder builder = org.apollo.integration.admin.api.platform.protection.result.UserPlaintextDataResult.builder();
        builder.errorCode(value.getErrorCode() == null ? null : org.apollo.integration.admin.api.platform.protection.ProtectedFieldRevealErrorCode.valueOf(value.getErrorCode().name()));
        builder.userId(value.getUserId());
        builder.userCode(value.getUserCode());
        builder.userType(value.getUserType());
        builder.username(value.getUsername());
        builder.name(value.getName());
        builder.nickname(value.getNickname());
        builder.email(value.getEmail());
        builder.emailVerified(value.getEmailVerified());
        builder.phoneNumber(value.getPhoneNumber());
        builder.phoneNumberVerified(value.getPhoneNumberVerified());
        builder.birthdate(value.getBirthdate());
        builder.gender(value.getGender());
        builder.address(value.getAddress());
        builder.avatar(value.getAvatar());
        builder.positionStatus(value.getPositionStatus());
        builder.status(value.getStatus());
        return builder.build();
    }

    public static org.apollo.integration.admin.api.shared.paging.PageResult<org.apollo.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult> toContract(
            org.apollo.oauth.administration.platform.application.model.PageResult<org.apollo.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult> page) {
        if (page == null) { return null; }
        return org.apollo.integration.admin.api.shared.paging.PageResult.of(
                page.getRecords() == null ? null : page.getRecords().stream()
                        .map(ProtectedFieldRevealContractMapper::toContract).collect(Collectors.toList()),
                page.getTotal(), page.getCurrent(), page.getSize());
    }
}
