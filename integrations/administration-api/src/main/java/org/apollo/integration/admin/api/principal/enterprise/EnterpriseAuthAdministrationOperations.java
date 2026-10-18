package org.apollo.integration.admin.api.principal.enterprise;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthActionResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthUpdateCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseAuthPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthResult;

import java.util.List;
import org.apollo.integration.admin.api.shared.paging.PageResult;

/**
 * 企业认证管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface EnterpriseAuthAdministrationOperations {

    /**
     * 分页企业认证。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<EnterpriseAuthResult> pageEnterpriseAuths(EnterpriseAuthPageQuery query);

    /**
     * 获取企业认证（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    EnterpriseAuthResult getEnterpriseAuthById(Long id);

    /**
     * 获取企业认证社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 处理结果
     */
    EnterpriseAuthResult getEnterpriseAuthBySocialCode(String socialCode);

    /**
     * 获取企业认证列表社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    List<EnterpriseAuthResult> getEnterpriseAuthListBySocialCode(String socialCode);

    /**
     * 获取企业认证（按用户ID）。
     *
     * @param userId 用户ID
     * @return 处理结果
     */
    EnterpriseAuthResult getEnterpriseAuthByUserId(Long userId);

    /**
     * 获取企业认证列表（按用户ID）。
     *
     * @param userId 用户ID
     * @return 结果列表，无匹配记录时为空
     */
    List<EnterpriseAuthResult> getEnterpriseAuthListByUserId(Long userId);

    /**
     * 保存企业认证。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseAuthActionResult saveEnterpriseAuth(EnterpriseAuthSaveCommand command);

    /**
     * 更新企业认证。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseAuthActionResult updateEnterpriseAuth(EnterpriseAuthUpdateCommand command);
}
