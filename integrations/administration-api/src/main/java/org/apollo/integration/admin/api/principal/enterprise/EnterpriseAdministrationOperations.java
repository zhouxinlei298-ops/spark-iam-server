package org.apollo.integration.admin.api.principal.enterprise;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseActionResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAndQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseUpdateCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterprisePageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;

import java.util.List;
import org.apollo.integration.admin.api.principal.user.ref.UserRef;
import org.apollo.integration.admin.api.shared.paging.PageResult;

/**
 * 企业管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface EnterpriseAdministrationOperations {

    /**
     * 分页企业。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<EnterpriseResult> pageEnterprises(EnterprisePageQuery query);

    /**
     * 查询企业列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<EnterpriseResult> listEnterprises(EnterpriseQuery query);

    /**
     * 获取企业（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    EnterpriseResult getEnterpriseById(Long id);

    /**
     * 获取企业（按编码）。
     *
     * @param socialCreditCode 统一社会信用代码
     * @return 处理结果
     */
    EnterpriseResult getEnterpriseByCode(String socialCreditCode);

    /**
     * 保存企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseActionResult saveEnterprise(EnterpriseSaveCommand command);

    /**
     * 更新企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseActionResult updateEnterprise(EnterpriseUpdateCommand command);

    /**
     * 注册企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseActionResult registerEnterprise(EnterpriseSaveCommand command);

    /**
     * 查询企业用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<UserRef> enterpriseUserList(EnterpriseQuery query);



    /**
     * 保存企业及资质批量。
     *
     * @param commands 命令参数
     * @return 是否成功
     */
    EnterpriseActionResult saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands);
}
