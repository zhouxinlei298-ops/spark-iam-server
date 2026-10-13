package org.apollo.oauth.administration.api.enterprise;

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
     * @param socialCreditCode 社交Credit编码参数
     * @return 处理结果
     */
    EnterpriseSubjectResult getEnterpriseSubjectByCode(String socialCreditCode);

    /**
     * 保存企业主体。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean saveEnterpriseSubject(EnterpriseSubjectSaveCommand command);

    /**
     * 更新企业主体。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    Boolean updateEnterpriseSubject(EnterpriseSubjectUpdateCommand command);
}
