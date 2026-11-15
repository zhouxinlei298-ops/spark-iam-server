package com.github.sparkzxl.integration.admin.api.principal.access.query;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色查询对象。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private String type;
    private String code;
    private String name;
    private String describe;
    private Boolean status;
    private Boolean editStatus;
}
