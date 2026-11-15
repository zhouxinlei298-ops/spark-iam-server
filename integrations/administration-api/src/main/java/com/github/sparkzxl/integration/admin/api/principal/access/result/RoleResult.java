package com.github.sparkzxl.integration.admin.api.principal.access.result;

import java.io.Serializable;
import java.time.LocalDateTime;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleResult implements Serializable {

    private static final long serialVersionUID = 3643193440428389317L;
    private Long id;
    private String type;
    private String typeName;
    private String code;
    private String name;
    private String describe;
    private Integer members;
    private Boolean status;
    private String statusName;
    private Boolean editStatus;
    private String editStatusName;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private String tenantId;
    private Map<String, Object> customData;
}
