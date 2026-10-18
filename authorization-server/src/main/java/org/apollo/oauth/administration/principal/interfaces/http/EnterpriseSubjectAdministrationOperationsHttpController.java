package org.apollo.oauth.administration.principal.interfaces.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseSubjectAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseSubjectResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseSubjectUpdateCommand;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 企业主体管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class EnterpriseSubjectAdministrationOperationsHttpController {

    private final EnterpriseSubjectAdministrationOperations operations;

    /**
     * 获取企业主体（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/enterprise-subjects/{id}")
    public EnterpriseSubjectResult getEnterpriseSubjectById(@PathVariable Long id) {
        return operations.getEnterpriseSubjectById(id);
    }

    /**
     * 获取企业主体（按编码）。
     *
     * @param socialCreditCode 社交Credit编码参数
     * @return 处理结果
     */
    @GetMapping("/enterprise-subjects:by-code")
    public EnterpriseSubjectResult getEnterpriseSubjectByCode(@RequestParam("socialCreditCode") String socialCreditCode) {
        return operations.getEnterpriseSubjectByCode(socialCreditCode);
    }

    /**
     * 保存企业主体。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-subjects")
    public Boolean saveEnterpriseSubject(@RequestBody EnterpriseSubjectSaveCommand command) {
        EnterpriseSubjectActionResult result = operations.saveEnterpriseSubject(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 更新企业主体。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-subjects/{id}")
    public Boolean updateEnterpriseSubject(@PathVariable Long id, @RequestBody EnterpriseSubjectUpdateCommand command) {
        bindPathId(id, command, EnterpriseSubjectUpdateCommand::getId,
                EnterpriseSubjectUpdateCommand::setId, "enterprise-subject update");
        EnterpriseSubjectActionResult result = operations.updateEnterpriseSubject(command);
        return result == null ? null : result.getSuccess();
    }
}
