package org.apollo.oauth.administration.organization.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseCaSaveCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业CA管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class EnterpriseCaAdministrationOperationsHttpController {

    private final EnterpriseCaAdministrationOperations operations;

    /**
     * 分页企业CA。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/enterprise-cas:page")
    public PageResult<EnterpriseCaResult> pageEnterpriseCas(@RequestBody EnterpriseCaPageQuery query) {
        return operations.pageEnterpriseCas(query);
    }

    /**
     * 查询企业CA社交编码列表。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/enterprise-cas:list-by-social-code")
    public List<EnterpriseCaResult> listEnterpriseCasBySocialCode(@RequestBody String socialCode) {
        return operations.listEnterpriseCasBySocialCode(socialCode);
    }

    /**
     * 获取企业CA参数。
     *
     * @param query 查询参数
     * @return 处理结果
     */
    @PostMapping("/enterprise-cas:by-param")
    public EnterpriseCaResult getEnterpriseCaByParam(@RequestBody EnterpriseCaQuery query) {
        return operations.getEnterpriseCaByParam(query);
    }

    /**
     * 保存企业CA。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-cas")
    public Boolean saveEnterpriseCa(@RequestBody EnterpriseCaSaveCommand command) {
        return operations.saveEnterpriseCa(command);
    }

    /**
     * 删除企业CA（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/enterprise-cas/{id}")
    public Boolean deleteEnterpriseCaById(@PathVariable Long id) {
        return operations.deleteEnterpriseCaById(id);
    }
}
