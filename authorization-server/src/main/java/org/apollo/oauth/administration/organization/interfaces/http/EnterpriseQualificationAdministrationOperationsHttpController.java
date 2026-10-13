package org.apollo.oauth.administration.organization.interfaces.http;

import com.github.sparkzxl.web.annotation.ResponseResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationAdministrationOperations;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationPageQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationQuery;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationResult;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationSaveCommand;
import org.apollo.oauth.administration.api.enterprise.EnterpriseQualificationUpdateCommand;
import org.apollo.oauth.administration.api.shared.PageResult;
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
        return operations.saveEnterpriseQualification(command);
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
        return operations.updateEnterpriseQualification(command);
    }

    /**
     * 删除企业资质（按主键）。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @DeleteMapping("/enterprise-qualifications/{id}")
    public Boolean deleteEnterpriseQualificationById(@PathVariable Long id) {
        return operations.deleteEnterpriseQualificationById(id);
    }
}
