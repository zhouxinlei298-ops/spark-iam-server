package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * 保护运行模式状态视图。
 *
 * @author zhouxinlei
 * @since 2026-10-13
 */
@Getter
@Setter
@Accessors(chain = true)
public class ProtectionModeStatusVO {

    private String scopeType;
    private String scopeId;
    private String featureStatus;
    private String runtimeMode;
    private String dataState;
    private Long modeVersion;
    private String previousMode;
    private String lastOperationType;
    private String reasonCode;
    private String operatorId;
    private String approvedBy;
    private LocalDateTime switchedAt;
    private String lastResultCode;
    private String lastFailureReasonCode;
}
