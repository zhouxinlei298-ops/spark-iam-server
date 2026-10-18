package org.apollo.integration.admin.api.principal.enterprise;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaActionResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseCaSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseCaQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseCaResult;

import java.util.List;
import org.apollo.integration.admin.api.shared.paging.PageResult;

/**
 * 企业CA管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface EnterpriseCaAdministrationOperations {

    /**
     * 分页企业CA。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<EnterpriseCaResult> pageEnterpriseCas(EnterpriseCaPageQuery query);

    /**
     * 查询企业CA社交编码列表。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    List<EnterpriseCaResult> listEnterpriseCasBySocialCode(String socialCode);

    /**
     * 获取企业CA参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    EnterpriseCaResult getEnterpriseCaByParam(EnterpriseCaQuery query);

    /**
     * 保存企业CA。
     *
     * @param command 命令参数
     * @return 是否成功
     */
    EnterpriseCaActionResult saveEnterpriseCa(EnterpriseCaSaveCommand command);

    /**
     * 删除企业CA（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    EnterpriseCaActionResult deleteEnterpriseCaById(Long id);
}
