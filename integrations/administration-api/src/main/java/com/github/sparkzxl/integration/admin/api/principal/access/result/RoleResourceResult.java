package com.github.sparkzxl.integration.admin.api.principal.access.result;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 角色资源结果。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoleResourceResult implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long roleId;
    private List<MenuInfoTreeResult> treeList;
    private List<Long> menuIdList;
    private List<Long> buttonIdList;
}
