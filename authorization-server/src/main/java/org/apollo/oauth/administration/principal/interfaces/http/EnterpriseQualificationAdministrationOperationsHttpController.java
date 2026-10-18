package org.apollo.oauth.administration.principal.interfaces.http;

import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationActionResult;
import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.integration.admin.api.principal.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationPageQuery;
import org.apollo.integration.admin.api.principal.enterprise.query.EnterpriseQualificationQuery;
import org.apollo.integration.admin.api.principal.enterprise.result.EnterpriseQualificationResult;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationSaveCommand;
import org.apollo.integration.admin.api.principal.enterprise.command.EnterpriseQualificationUpdateCommand;
import org.apollo.integration.admin.api.shared.paging.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.apollo.oauth.administration.shared.interfaces.http.AdministrationPathIdGuard.bindPathId;

/**
 * 企业资质管理操作 HTTP 接口。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/api/v1")
@RequiredArgsConstructor
public class EnterpriseQualificationAdministrationOperationsHttpController {

    private final EnterpriseQualificationAdministrationOperations operations;

    /**
     * 分页企业资质。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @PostMapping("/enterprise-qualifications:page")
    public PageResult<EnterpriseQualificationResult> pageEnterpriseQualifications(@RequestBody EnterpriseQualificationPageQuery query) {
        return operations.pageEnterpriseQualifications(query);
    }

    /**
     * 查询企业资质列表。
     *
     * @param query 查询参数
     * @return 结果列表，无匹配记录时为空
     */
    @PostMapping("/enterprise-qualifications:list")
    public List<EnterpriseQualificationResult> listEnterpriseQualifications(@RequestBody EnterpriseQualificationQuery query) {
        return operations.listEnterpriseQualifications(query);
    }

    /**
     * 获取企业资质（按主键）。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @GetMapping("/enterprise-qualifications/{id}")
    public EnterpriseQualificationResult getEnterpriseQualificationById(@PathVariable Long id) {
        return operations.getEnterpriseQualificationById(id);
    }

    /**
     * 保存企业资质。
     *
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-qualifications")
    public Boolean saveEnterpriseQualification(@RequestBody EnterpriseQualificationSaveCommand command) {
        EnterpriseQualificationActionResult result = operations.saveEnterpriseQualification(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 更新企业资质。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 是否成功
     */
    @PostMapping("/enterprise-qualifications/{id}")
    public Boolean updateEnterpriseQualification(@PathVariable Long id, @RequestBody EnterpriseQualificationUpdateCommand command) {
        bindPathId(id, command, EnterpriseQualificationUpdateCommand::getId,
                EnterpriseQualificationUpdateCommand::setId, "enterprise-qualification update");
        EnterpriseQualificationActionResult result = operations.updateEnterpriseQualification(command);
        return result == null ? null : result.getSuccess();
    }

    /**
     * 删除企业资质（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/enterprise-qualifications/{id}")
    public Boolean deleteEnterpriseQualificationById(@PathVariable Long id) {
        EnterpriseQualificationActionResult result = operations.deleteEnterpriseQualificationById(id);
        return result == null ? null : result.getSuccess();
    }
}
