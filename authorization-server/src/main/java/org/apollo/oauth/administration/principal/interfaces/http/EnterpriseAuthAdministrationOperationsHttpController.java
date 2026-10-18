package org.apollo.oauth.administration.principal.interfaces.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAuthAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseAuthPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseAuthResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAuthUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 企业认证管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class EnterpriseAuthAdministrationOperationsHttpController {

    private final EnterpriseAuthAdministrationOperations operations;

    /**
     * 分页企业认证。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/enterprise-auths:page")
    public PageResult<EnterpriseAuthResult> pageEnterpriseAuths(@RequestBody EnterpriseAuthPageQuery query) {
        return operations.pageEnterpriseAuths(query);
    }

    /**
     * 获取企业认证（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/enterprise-auths/{id}")
    public EnterpriseAuthResult getEnterpriseAuthById(@PathVariable Long id) {
        return operations.getEnterpriseAuthById(id);
    }

    /**
     * 获取企业认证社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 处理结果
     */
    @GetMapping("/enterprise-auths:by-social-code")
    public EnterpriseAuthResult getEnterpriseAuthBySocialCode(@RequestParam("socialCode") String socialCode) {
        return operations.getEnterpriseAuthBySocialCode(socialCode);
    }

    /**
     * 获取企业认证列表社交编码。
     *
     * @param socialCode 社交编码参数
     * @return 结果列表，无匹配记录时为空
     */
    @GetMapping("/enterprise-auths:list-by-social-code")
    public List<EnterpriseAuthResult> getEnterpriseAuthListBySocialCode(@RequestParam("socialCode") String socialCode) {
        return operations.getEnterpriseAuthListBySocialCode(socialCode);
    }

    /**
     * 获取企业认证（按用户ID）。
     *
     * @param userId 用户ID
     * @return 处理结果
     */
    @GetMapping("/enterprise-auths:by-user")
    public EnterpriseAuthResult getEnterpriseAuthByUserId(@RequestParam("userId") Long userId) {
        return operations.getEnterpriseAuthByUserId(userId);
    }

    /**
     * 获取企业认证列表（按用户ID）。
     *
     * @param userId 用户ID
     * @return 结果列表，无匹配记录时为空
     */
    @GetMapping("/enterprise-auths:list-by-user")
    public List<EnterpriseAuthResult> getEnterpriseAuthListByUserId(@RequestParam("userId") Long userId) {
        return operations.getEnterpriseAuthListByUserId(userId);
    }

    /**
     * 保存企业认证。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-auths")
    public Boolean saveEnterpriseAuth(@RequestBody EnterpriseAuthSaveCommand command) {
        EnterpriseAuthActionResult result = operations.saveEnterpriseAuth(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 更新企业认证。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-auths/{id}")
    public Boolean updateEnterpriseAuth(@PathVariable Long id, @RequestBody EnterpriseAuthUpdateCommand command) {
        bindPathId(id, command, EnterpriseAuthUpdateCommand::getId,
                EnterpriseAuthUpdateCommand::setId, "enterprise-auth update");
        EnterpriseAuthActionResult result = operations.updateEnterpriseAuth(command);
        return result == null ? null : result.getSuccess();
    }
}
