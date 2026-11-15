package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 租户初始化模板数据，不携带持久化映射。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Accessors(chain = true)
public class TemplateFieldProvisioningCommand {
    private Long id;
    private String templateId;
    private String templateCode;
    private String displayName;
    private String fieldType;
    private String fieldTypeName;
    private String fieldCode;
    private String fieldName;
    private String defaultValue;
    private Boolean isVisible;
    private Boolean isUnique;
    private Boolean allowEdit;
    private Boolean allowNull;
    private String patternRegexp;
    private String dataSource;
    private Boolean isDelete;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private String tenantId;
}
