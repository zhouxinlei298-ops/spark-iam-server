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
public class TemplateProvisioningCommand {
    private Long id;
    private String templateId;
    private String templateCode;
    private String templateName;
    private Integer sort;
    private Integer version;
    private Boolean isDelete;
    private Boolean status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private String tenantId;
}
