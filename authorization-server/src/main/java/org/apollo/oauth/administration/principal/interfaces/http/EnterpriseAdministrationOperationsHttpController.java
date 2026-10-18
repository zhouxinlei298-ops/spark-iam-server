package org.apollo.oauth.administration.principal.interfaces.http;

import org.apollo.integration.admin.api.principal.onboarding.EnterpriseOnboardingAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.ref.EnterpriseRef;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseAndQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterprisePageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseUpdateCommand;
import org.apollo.integration.admin.api.principal.onboarding.command.OnboardEnterpriseCommand;
import org.apollo.integration.admin.api.principal.user.ref.UserRef;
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
    private final EnterpriseOnboardingAdministrationOperations onboardingOperations;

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
        EnterpriseActionResult result = operations.saveEnterprise(command);
        return result == null ? null : result.getSuccess();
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
        EnterpriseActionResult result = operations.updateEnterprise(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 注册企业。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprises:register")
    public Boolean registerEnterprise(@RequestBody EnterpriseSaveCommand command) {
        EnterpriseActionResult result = operations.registerEnterprise(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 查询企业用户列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/enterprises:users")
    public List<UserRef> enterpriseUserList(@RequestBody EnterpriseQuery query) {
        return operations.enterpriseUserList(query);
    }

    /**
     * 注册企业用户。
     *
     * @param command command参数
     * @return 处理结果
     */
    @PostMapping("/enterprises:register-user")
    public EnterpriseRef onboardEnterprise(@RequestBody OnboardEnterpriseCommand command) {
        return onboardingOperations.onboardEnterprise(command);
    }

    /**
     * 保存企业And资质批量。
     *
     * @param commands commands参数
     * @return 是否成功
     */
    @PostMapping("/enterprises:save-with-qualifications")
    public Boolean saveEnterpriseAndQualificationBatch(@RequestBody List<EnterpriseAndQualificationSaveCommand> commands) {
        EnterpriseActionResult result = operations.saveEnterpriseAndQualificationBatch(commands);
        return result == null ? null : result.getSuccess();
    }
}
