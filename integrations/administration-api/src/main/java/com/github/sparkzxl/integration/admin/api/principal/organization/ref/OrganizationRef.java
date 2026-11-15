package com.github.sparkzxl.integration.admin.api.principal.organization.ref;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Organization 的稳定身份与展示引用；不携带审计、扩展属性或敏感联系字段。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationRef implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String label;
    private String abbreviation;
    private String organizationType;
    private String organizationTypeName;
    private Long parentId;
    private String parentName;
    private Boolean status;
}
