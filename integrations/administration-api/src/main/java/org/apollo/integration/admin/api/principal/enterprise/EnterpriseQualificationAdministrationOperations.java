package org.apollo.integration.admin.api.principal.enterprise;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationActionResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationUpdateCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationResult;

import java.util.List;
import org.apollo.integration.admin.api.shared.paging.PageResult;

/**
 * 企业资质管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface EnterpriseQualificationAdministrationOperations {

    /**
     * 分页企业资质。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<EnterpriseQualificationResult> pageEnterpriseQualifications(EnterpriseQualificationPageQuery query);

    /**
     * 查询企业资质列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    List<EnterpriseQualificationResult> listEnterpriseQualifications(EnterpriseQualificationQuery query);

    /**
     * 获取企业资质（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    EnterpriseQualificationResult getEnterpriseQualificationById(Long id);

    /**
     * 保存企业资质。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseQualificationActionResult saveEnterpriseQualification(EnterpriseQualificationSaveCommand command);

    /**
     * 更新企业资质。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseQualificationActionResult updateEnterpriseQualification(EnterpriseQualificationUpdateCommand command);

    /**
     * 删除企业资质（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    EnterpriseQualificationActionResult deleteEnterpriseQualificationById(Long id);
}
