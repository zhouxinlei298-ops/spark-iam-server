package org.apollo.oauth.administration.protection.application.model;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护运行模式切换请求。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionModeSwitchDTO {

    private Long expectedVersion;
    private String featureStatus;
    private String runtimeMode;
    private String dataState;
    private String operationType;
    private String reasonCode;
    private String approvedBy;
}
