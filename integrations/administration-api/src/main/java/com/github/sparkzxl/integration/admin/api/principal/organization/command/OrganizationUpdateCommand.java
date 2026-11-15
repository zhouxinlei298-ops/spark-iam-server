package com.github.sparkzxl.integration.admin.api.principal.organization.command;

import java.io.Serializable;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织更新命令对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationUpdateCommand implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String label;
    private String abbreviation;
    private String organizationType;
    private String organizationTypeName;
    private Long parentId;
    private Integer sort;
    private Boolean status;
    private String describe;
    private Boolean checkLabel;
    /**
     * custom数据
     */
    private Map<String, Object> customData;
}
