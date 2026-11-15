package com.github.sparkzxl.integration.admin.api.principal.organization.query;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 组织组分页查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationGroupPageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private long current;
    private long size;
    private Long id;
    private String code;
    private String name;
    private String type;
    private Integer sort;
    private Boolean status;
    private String describe;
    private List<String> excludeCodeList;
}
