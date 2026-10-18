package org.apollo.integration.admin.api.principal.enterprise;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectActionResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectUpdateCommand;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectResult;

/**
 * 企业主体管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface EnterpriseSubjectAdministrationOperations {

    /**
     * 获取企业主体（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    EnterpriseSubjectResult getEnterpriseSubjectById(Long id);

    /**
     * 获取企业主体（按编码）。
     *
     * @param socialCreditCode 统一社会信用代码
     * @return 处理结果
     */
    EnterpriseSubjectResult getEnterpriseSubjectByCode(String socialCreditCode);

    /**
     * 保存企业主体。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseSubjectActionResult saveEnterpriseSubject(EnterpriseSubjectSaveCommand command);

    /**
     * 更新企业主体。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseSubjectActionResult updateEnterpriseSubject(EnterpriseSubjectUpdateCommand command);
}
