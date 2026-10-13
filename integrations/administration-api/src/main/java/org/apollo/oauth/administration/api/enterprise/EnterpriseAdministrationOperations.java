package org.apollo.oauth.administration.api.enterprise;

import java.util.List;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;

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
     * @param socialCreditCode 社交Credit编码参数
     * @return 处理结果
     */
    EnterpriseResult getEnterpriseByCode(String socialCreditCode);

    /**
     * 保存企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean saveEnterprise(EnterpriseSaveCommand command);

    /**
     * 更新企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean updateEnterprise(EnterpriseUpdateCommand command);

    /**
     * 注册企业。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean registerEnterprise(EnterpriseSaveCommand command);

    /**
     * 查询企业用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<UserResult> enterpriseUserList(EnterpriseQuery query);

    /**
     * 注册企业用户。
     *
     * @param command 命令参数
     * @return 处理结果
     */
    EnterpriseResult registerEnterpriseUser(EnterpriseUserRegisterCommand command);

    /**
     * 保存企业And资质批量。
     *
     * @param commands 命令参数
     * @return 是否成功
     */
    Boolean saveEnterpriseAndQualificationBatch(List<EnterpriseAndQualificationSaveCommand> commands);
}
