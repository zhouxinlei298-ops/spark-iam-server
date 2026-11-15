package com.github.sparkzxl.integration.admin.api.principal.organization.query;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.github.sparkzxl.integration.admin.api.shared.query.AttributeCondition;

/**
 * 组织分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationPageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
    private List<Long> idList;
    private String organizationType;
    private List<String> organizationTypeList;
    private String label;
    private Long parentId;
    private List<Long> parentIdList;
    private String parentName;
    private Boolean status;
    private Integer deepPath;
    private LocalDate queryDate;
    private Boolean rbacEnabled;
    private List<AttributeCondition> conditionList;
}
