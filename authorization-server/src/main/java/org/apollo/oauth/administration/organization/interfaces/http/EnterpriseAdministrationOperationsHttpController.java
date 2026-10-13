package org.apollo.oauth.administration.organization.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseAndQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterprisePageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUpdateCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseUserRegisterCommand;
import org.apollo.oauth.administration.api.identity.UserResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 企业管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class EnterpriseAdministrationOperationsHttpController {

    private final EnterpriseAdministrationOperations operations;

    /**
     * 分页企业。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/enterprises:page")
    public PageResult<EnterpriseResult> pageEnterprises(@RequestBody EnterprisePageQuery query) {
        return operations.pageEnterprises(query);
    }

    /**
     * 查询企业列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/enterprises:list")
    public List<EnterpriseResult> listEnterprises(@RequestBody EnterpriseQuery query) {
        return operations.listEnterprises(query);
    }

    /**
     * 获取企业（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/enterprises/{id}")
    public EnterpriseResult getEnterpriseById(@PathVariable Long id) {
        return operations.getEnterpriseById(id);
    }

    /**
     * 获取企业（按编码）。
     *
     * @param socialCreditCode 社交Credit编码参数
     * @return 处理结果
     */
    @GetMapping("/enterprises:by-code")
    public EnterpriseResult getEnterpriseByCode(@RequestParam("socialCreditCode") String socialCreditCode) {
        return operations.getEnterpriseByCode(socialCreditCode);
    }

    /**
     * 保存企业。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprises")
    public Boolean saveEnterprise(@RequestBody EnterpriseSaveCommand command) {
        return operations.saveEnterprise(command);
    }

    /**
     * 更新企业。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprises/{id}")
    public Boolean updateEnterprise(@PathVariable Long id, @RequestBody EnterpriseUpdateCommand command) {
        bindPathId(id, command, EnterpriseUpdateCommand::getId, EnterpriseUpdateCommand::setId, "enterprise update");
        return operations.updateEnterprise(command);
    }

    /**
     * 注册企业。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprises:register")
    public Boolean registerEnterprise(@RequestBody EnterpriseSaveCommand command) {
        return operations.registerEnterprise(command);
    }

    /**
     * 查询企业用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/enterprises:users")
    public List<UserResult> enterpriseUserList(@RequestBody EnterpriseQuery query) {
        return operations.enterpriseUserList(query);
    }

    /**
     * 注册企业用户。
     *
     * @param command command参数
     * @return 处理结果
     */
    @PostMapping("/enterprises:register-user")
    public EnterpriseResult registerEnterpriseUser(@RequestBody EnterpriseUserRegisterCommand command) {
        return operations.registerEnterpriseUser(command);
    }

    /**
     * 保存企业And资质批量。
     *
     * @param commands commands参数
     * @return 是否成功
     */
    @PostMapping("/enterprises:save-with-qualifications")
    public Boolean saveEnterpriseAndQualificationBatch(@RequestBody List<EnterpriseAndQualificationSaveCommand> commands) {
        return operations.saveEnterpriseAndQualificationBatch(commands);
    }
}
