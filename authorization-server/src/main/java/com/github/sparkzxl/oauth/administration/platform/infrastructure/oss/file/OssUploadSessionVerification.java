package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssUploadSessionStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;

/**
 * <p>
 * 上传会话归属校验
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-08 11:33
 */
public class OssUploadSessionVerification {

    /**
     * 授权。
     *
     * @param row      row参数
     * @param identity 身份参数
     */
    public static void authorize(OssUploadSession row, AuthenticatedUserContext identity) {
        if (!identity.requiredTenantId().equals(row.getTenantId())
                || !identity.requiredSubject().equals(row.getOwnerSubjectId())) {
            throw new SecurityException("上传会话归属不匹配");
        }
        if (!OssUploadSessionStatusEnum.COMPLETED.getCode().equals(row.getStatus())
                && !OssUploadSessionStatusEnum.ABORTED.getCode().equals(row.getStatus())
                && !row.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new IllegalStateException("上传会话已过期");
        }
    }
}
