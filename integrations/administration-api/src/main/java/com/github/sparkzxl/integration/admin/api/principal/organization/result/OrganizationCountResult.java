package com.github.sparkzxl.integration.admin.api.principal.organization.result;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 查询匹配数量，不是实体 ID。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationCountResult implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long count;

    public static OrganizationCountResult of(Long value) {
        return new OrganizationCountResult(value);
    }
}
