package com.github.sparkzxl.integration.admin.api.principal.organization.result;

import java.io.Serializable;
import java.time.LocalDateTime;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 岗位结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StationResult implements Serializable {

    private static final long serialVersionUID = 8121390623721612424L;
    private Long id;
    private String type;
    private String typeName;
    private String code;
    private String name;
    private Boolean status;
    private String statusName;
    private String describe;
    private Integer members;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private Map<String, Object> customData;
    private String tenantId;
}
