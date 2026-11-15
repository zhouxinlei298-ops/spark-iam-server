package com.github.sparkzxl.integration.admin.api.principal.access;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleActionResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleWriteResult;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleUpdateCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RolePageQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.query.RoleQuery;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResult;

import java.util.List;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * 角色管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface RoleAdministrationOperations {

    /**
     * 分页角色。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<RoleResult> pageRoles(RolePageQuery query);

    /**
     * 查询角色列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<RoleResult> listRoles(RoleQuery query);

    /**
     * 获取角色（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    RoleResult getRoleById(Long id);

    /**
     * 保存角色。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    RoleWriteResult saveRole(RoleSaveCommand command);

    /**
     * 更新角色。
     *
     * @param command 命令参数
     * @return 包含实体 ID的结果
     */
    RoleWriteResult updateRole(RoleUpdateCommand command);

    /**
     * 删除角色（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    RoleActionResult deleteRoleById(Long id);
}
