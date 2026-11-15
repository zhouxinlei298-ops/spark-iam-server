package com.github.sparkzxl.integration.admin.api.principal.organization.result;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保存或更新后的实体 ID，不是受影响行数。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrganizationWriteResult implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;

    public static OrganizationWriteResult of(Long value) {
        return new OrganizationWriteResult(value);
    }
}
