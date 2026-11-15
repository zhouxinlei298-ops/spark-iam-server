package com.github.sparkzxl.integration.admin.api.principal.access.ref;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Role 的稳定身份与展示引用；不携带审计、扩展属性或敏感联系字段。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleRef implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String name;
    private String type;
    private String typeName;
    private Boolean status;
    private String statusName;
}
