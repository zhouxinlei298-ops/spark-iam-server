package com.github.sparkzxl.integration.admin.api.principal.organization.result;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String label;
    private String abbreviation;
    private String organizationType;
    private String organizationTypeName;
    private Long parentId;
    private String parentName;
    private Integer sort;
    private Boolean status;
    private String describe;
    private Long createdBy;
    private LocalDateTime createdAt;
    private Long updatedBy;
    private LocalDateTime updatedAt;
    private String tenantId;
    /**
     * custom数据
     */
    private Map<String, Object> customData;
}
