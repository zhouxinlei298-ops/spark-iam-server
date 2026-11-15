package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.interfaces.FlowGraphContractGuard;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftConditionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphValidationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftNodeInsertDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowPublishValidator;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAdministrationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.web.bind.annotation.*;

/**
 * 租户自定义 Flow 管理 API。
 *
 * <p>实现写时复制、发布、恢复默认和差异比较。
 * 仅租户权限可访问。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/tenant/auth-flows")
@Api(tags = {"租户 Flow 管理"})
@RequiredArgsConstructor
public class TenantFlowAdministrationController {

    private final TenantFlowAdministrationService tenantFlowService;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 查询ions。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查看租户所有 FlowType 的选择状态")
    @HttpRequestLog("查看租户Flow选择状态")
    @GetMapping("/selections")
    public List<Map<String, Object>> selections() {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "当前租户不能为空");
        return tenantFlowService.getSelections(tenantId);
    }

    /**
     * 草稿。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查看当前租户的未发布 Flow 草稿")
    @HttpRequestLog("查看租户 Flow 草稿")
    @GetMapping("/drafts")
    public List<Map<String, Object>> drafts() {
        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "当前租户不能为空");
        return tenantFlowService.getDrafts(tenantId);
    }

    /**
     * 自定义。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 键值对结果
     */
    @ApiOperation("从当前默认写时复制租户草稿")
    @HttpRequestLog("创建租户 Flow 草稿")
    @PostMapping("/{flowType}/customize")
    public Map<String, Object> customize(@RequestParam String tenantId, @PathVariable String flowType) {
        return tenantFlowService.customize(tenantId, flowType);
    }

    /**
     * 获取草稿。
     *
     * @param id 主键ID
     * @return 键值对结果
     */
    @ApiOperation("查看租户草稿图聚合（含元数据、节点和边）")
    @HttpRequestLog("查看租户 Flow 草稿图聚合")
    @GetMapping("/drafts/{id}")
    public Map<String, Object> getDraft(@PathVariable Long id) {
        return tenantFlowService.getDraft(id);
    }

    /**
     * 草稿图。
     *
     * @param id            主键ID
     * @param graphContract 图Contract参数
     * @return 结果对象
     */
    @ApiOperation("查看租户 Flow 草稿图")
    @HttpRequestLog("查看租户 Flow 草稿图")
    @GetMapping("/drafts/{id}/graph")
    public FlowGraphVO draftGraph(@PathVariable Long id, @RequestParam(required = false) String graphContract) {
        FlowGraphContractGuard.requireV2(graphContract);
        return tenantFlowService.getDraftGraph(id);
    }

    /**
     * 更新草稿图。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 是否成功
     */
    @ApiOperation("原子保存租户 Flow 草稿图")
    @HttpRequestLog("保存租户 Flow 草稿图")
    @PutMapping("/drafts/{id}/graph")
    public Boolean updateDraftGraph(@PathVariable Long id, @RequestBody FlowDraftGraphUpdateDTO graph) {
        return tenantFlowService.updateDraftGraph(id, graph);
    }

    /**
     * 新增草稿节点。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 结果对象
     */
    @ApiOperation("向租户草稿任务清单插入新任务")
    @HttpRequestLog("插入租户 Flow 任务")
    @PostMapping("/drafts/{id}/nodes:insert")
    public FlowGraphVO insertDraftNode(@PathVariable Long id, @RequestBody FlowDraftNodeInsertDTO command) {
        return tenantFlowService.insertDraftNode(id, command);
    }

    /**
     * 移除草稿节点。
     *
     * @param id          主键ID
     * @param flowNodeKey 流程节点键参数
     * @param lockVersion lock版本参数
     * @return 结果对象
     */
    @ApiOperation("删除租户草稿任务")
    @HttpRequestLog("删除租户 Flow 任务")
    @DeleteMapping("/drafts/{id}/nodes/{flowNodeKey}")
    public FlowGraphVO removeDraftNode(@PathVariable Long id, @PathVariable String flowNodeKey,
                                       @RequestParam(required = false) Integer lockVersion) {
        return tenantFlowService.removeDraftNode(id, flowNodeKey, lockVersion);
    }

    /**
     * 更新草稿节点条件。
     *
     * @param id          主键ID
     * @param flowNodeKey 流程节点键参数
     * @param command     command参数
     * @return 结果对象
     */
    @ApiOperation("更新租户草稿任务条件评估器")
    @HttpRequestLog("更新租户 Flow 任务条件")
    @PutMapping("/drafts/{id}/nodes/{flowNodeKey}/condition")
    public FlowGraphVO updateDraftNodeCondition(@PathVariable Long id, @PathVariable String flowNodeKey,
                                                @RequestBody FlowDraftConditionUpdateDTO command) {
        return tenantFlowService.updateDraftNodeCondition(id, flowNodeKey,
                command.getConditionEvaluatorId(), command.getLockVersion());
    }

    /**
     * 校验草稿图。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 处理结果
     */
    @ApiOperation("校验待保存的租户 Flow 草稿图")
    @HttpRequestLog("校验租户 Flow 草稿图")
    @PostMapping("/drafts/{id}/graph:validate")
    public FlowDraftGraphValidationResult validateDraftGraph(@PathVariable Long id,
                                                             @RequestBody FlowDraftGraphUpdateDTO graph) {
        return tenantFlowService.validateDraftGraph(id, graph);
    }

    /**
     * 预览草稿图Mutation。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 处理结果
     */
    @ApiOperation("预检租户 Flow 草稿图变更影响")
    @HttpRequestLog("预检租户 Flow 草稿图变更")
    @PostMapping("/drafts/{id}/graph:preview-mutation")
    public FlowDraftMutationPreview previewDraftGraphMutation(@PathVariable Long id,
                                                              @RequestBody FlowDraftGraphUpdateDTO graph) {
        return tenantFlowService.previewDraftGraphMutation(id, graph);
    }

    /**
     * 校验草稿。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @ApiOperation("校验租户草稿")
    @HttpRequestLog("校验租户 Flow 草稿")
    @PostMapping("/drafts/{id}/validate")
    public FlowPublishValidator.ValidationResult validateDraft(@PathVariable Long id) {
        return tenantFlowService.validateDraft(id);
    }

    /**
     * 删除草稿。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation("删除租户 Flow 草稿及其结果边、执行步骤")
    @HttpRequestLog("删除租户 Flow 草稿")
    @DeleteMapping("/drafts/{id}")
    public Boolean deleteDraft(@PathVariable Long id) {
        return tenantFlowService.deleteDraft(id);
    }

    /**
     * 发布草稿。
     *
     * @param id          主键ID
     * @param lockVersion lock版本参数
     * @return 键值对结果
     */
    @ApiOperation("发布租户草稿，切换为 CUSTOM")
    @HttpRequestLog("发布租户 Flow 草稿")
    @PostMapping("/drafts/{id}/publish")
    public Map<String, Object> publishDraft(@PathVariable Long id, @RequestParam(required = false) Integer lockVersion) {
        return tenantFlowService.publishDraft(id, lockVersion);
    }

    /**
     * restore默认。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 是否成功
     */
    @ApiOperation("恢复默认，切回 INHERIT_DEFAULT")
    @HttpRequestLog("恢复租户 Flow 默认")
    @PostMapping("/{flowType}/restore-default")
    public Boolean restoreDefault(@RequestParam String tenantId, @PathVariable String flowType) {
        return tenantFlowService.restoreDefault(tenantId, flowType);
    }

    /**
     * diff默认。
     *
     * @param tenantId 租户ID
     * @param flowType 流程类型参数
     * @return 键值对结果
     */
    @ApiOperation("与当前平台默认比较差异")
    @HttpRequestLog("比较租户与默认 Flow 差异")
    @GetMapping("/{flowType}/diff-default")
    public Map<String, Object> diffWithDefault(@RequestParam String tenantId, @PathVariable String flowType) {
        return tenantFlowService.diffWithDefault(tenantId, flowType);
    }

    /**
     * 解析d图。
     *
     * @param tenantId      租户ID
     * @param flowType      流程类型参数
     * @param graphContract 图Contract参数
     * @return 结果对象
     */
    @ApiOperation("查看租户当前生效流程图")
    @HttpRequestLog("查看租户当前生效 Flow 图")
    @GetMapping("/{flowType}/resolved-graph")
    public FlowGraphVO resolvedGraph(@RequestParam String tenantId, @PathVariable String flowType,
                                     @RequestParam(required = false) String graphContract) {
        FlowGraphContractGuard.requireV2(graphContract);
        return tenantFlowService.getResolvedGraph(tenantId, flowType);
    }

    /**
     * 版本历史。
     *
     * @param tenantId 租户ID
     * @param flowKey  流程键参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查看租户版本历史")
    @HttpRequestLog("查看租户 Flow 版本历史")
    @GetMapping("/{flowKey}/versions")
    public List<Map<String, Object>> versionHistory(@RequestParam String tenantId, @PathVariable String flowKey) {
        return tenantFlowService.getVersionHistory(tenantId, flowKey);
    }

}
