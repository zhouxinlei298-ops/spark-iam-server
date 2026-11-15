package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.iam.flow.FlowType;
import com.github.sparkzxl.log.annotation.HttpRequestLog;
import com.github.sparkzxl.web.annotation.ResponseResult;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftConditionUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftGraphValidationResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftMutationPreview;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowDraftNodeInsertDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowGraphViewMode;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowListVO;
import com.github.sparkzxl.oauth.administration.platform.application.model.PlatformFlowVersionVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowMetricsRecorder;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowPublishValidator;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminPermission;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuarded;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowAdministrationService;
import org.springframework.web.bind.annotation.*;

/**
 * 平台默认 Flow 管理 API。
 *
 * <p>实现 DRAFT -> PUBLISHED -> RETIRED 生命周期管理。
 * 仅平台权限可访问。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Slf4j
@ResponseResult
@RestController
@RequestMapping("/admin/platform/auth-flows")
@Api(tags = {"平台默认 Flow 管理"})
@RequiredArgsConstructor
public class PlatformFlowAdministrationController {

    private final PlatformFlowAdministrationService platformFlowService;
    private final FlowMetricsRecorder metricsRecorder;
    private final FlowContentHashRecalculationService contentHashRecalculationService;
    private final SensitiveOperationGuardPort sensitiveOperationGuard;

    /**
     * 指标。
     *
     * @return 处理结果
     */
    @ApiOperation("查询 Flow 指标快照")
    @HttpRequestLog("查询 Flow 指标")
    @GetMapping("/metrics")
    public java.util.Map<String, Long> metrics() {
        return metricsRecorder.snapshot();
    }

    /**
     * recalculate内容Hashes。
     *
     * @param apply    apply参数
     * @param tenantId 租户ID
     * @param flowKey  流程键参数
     * @return 处理结果
     */
    @ApiOperation("按当前算法规重算已发布/已退役 Flow 定义的 content_hash（一次性迁移入口，默认仅预演）")
    @HttpRequestLog("重算 Flow 定义内容摘要")
    @PostMapping("/content-hashes:recalculate")
    public FlowContentHashRecalculationResult recalculateContentHashes(
            @RequestParam(defaultValue = "false") boolean apply,
            @RequestParam(required = false) String tenantId,
            @RequestParam(required = false) String flowKey) {
        return contentHashRecalculationService.recalculate(apply, tenantId, flowKey);
    }

    /**
     * 查询平台流程列表。
     *
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查看所有 FlowType 的当前发布版本和草稿")
    @HttpRequestLog("查看平台 Flow 列表")
    @GetMapping("/list")
    public List<PlatformFlowListVO> listPlatformFlows() {
        return platformFlowService.listPlatformFlows();
    }

    /**
     * 查询Registered任务列表。
     *
     * @param flowType 流程类型参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("按 Flow 类型查看当前已注册的 FlowTask")
    @HttpRequestLog("查看已注册 FlowTask")
    @GetMapping("/tasks")
    public List<Map<String, Object>> listRegisteredTasks(@RequestParam String flowType) {
        return platformFlowService.listRegisteredTasks(FlowType.fromValue(flowType));
    }

    /**
     * 查询条件Evaluators列表。
     *
     * @param flowType 流程类型参数
     * @param taskId   任务ID
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("按 Flow 类型查看当前已注册的条件评估器")
    @HttpRequestLog("查看已注册条件评估器")
    @GetMapping("/condition-evaluators")
    public List<Map<String, Object>> listConditionEvaluators(@RequestParam String flowType,
                                                             @RequestParam(required = false) String taskId) {
        return platformFlowService.listConditionEvaluators(FlowType.fromValue(flowType), taskId);
    }

    /**
     * 版本历史。
     *
     * @param flowKey 流程键参数
     * @return 结果列表，无匹配记录时为空
     */
    @ApiOperation("查看版本历史")
    @HttpRequestLog("查看平台 Flow 版本历史")
    @GetMapping("/{flowKey}/versions")
    public List<PlatformFlowVersionVO> versionHistory(@PathVariable String flowKey) {
        return platformFlowService.getVersionHistory(flowKey);
    }

    /**
     * 版本图。
     *
     * @param flowKey       流程键参数
     * @param version       版本号
     * @param graphContract 图Contract参数
     * @param view          view参数
     * @return 结果对象
     */
    @ApiOperation("查看指定平台版本的流程图")
    @HttpRequestLog("查看平台 Flow 图")
    @GetMapping("/{flowKey}/versions/{version}/graph")
    public FlowGraphVO versionGraph(@PathVariable String flowKey, @PathVariable Integer version,
                                    @RequestParam(required = false) String graphContract,
                                    @RequestParam(required = false) String view) {
        FlowGraphContractGuard.requireV2(graphContract);
        return platformFlowService.getVersionGraph(flowKey, version, FlowGraphViewMode.fromValue(view));
    }

    /**
     * 创建草稿。
     *
     * @param flowType 流程类型参数
     * @return 键值对结果
     */
    @ApiOperation("基于当前发布版本创建草稿")
    @HttpRequestLog("创建平台 Flow 草稿")
    @PostMapping("/{flowType}/drafts")
    public Map<String, Object> createDraft(@PathVariable String flowType) {
        return platformFlowService.createDraft(flowType);
    }

    /**
     * 获取草稿。
     *
     * @param id 主键ID
     * @return 键值对结果
     */
    @ApiOperation("查看草稿图聚合（含元数据、节点和边）")
    @HttpRequestLog("查看平台 Flow 草稿详情")
    @GetMapping("/drafts/{id}")
    public Map<String, Object> getDraft(@PathVariable Long id) {
        return platformFlowService.getDraft(id);
    }

    /**
     * 草稿图。
     *
     * @param id            主键ID
     * @param graphContract 图Contract参数
     * @param view          view参数
     * @return 结果对象
     */
    @ApiOperation("查看平台 Flow 草稿图")
    @HttpRequestLog("查看平台 Flow 草稿图")
    @GetMapping("/drafts/{id}/graph")
    public FlowGraphVO draftGraph(@PathVariable Long id, @RequestParam(required = false) String graphContract,
                                  @RequestParam(required = false) String view) {
        FlowGraphContractGuard.requireV2(graphContract);
        return platformFlowService.getDraftGraph(id, FlowGraphViewMode.fromValue(view));
    }

    /**
     * 更新草稿图。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 是否成功
     */
    @ApiOperation("原子保存平台 Flow 草稿图")
    @HttpRequestLog("保存平台 Flow 草稿图")
    @PutMapping("/drafts/{id}/graph")
    public Boolean updateDraftGraph(@PathVariable Long id, @RequestBody FlowDraftGraphUpdateDTO graph) {
        return platformFlowService.updateDraftGraph(id, graph);
    }

    /**
     * 新增草稿节点。
     *
     * @param id      主键ID
     * @param command command参数
     * @return 结果对象
     */
    @ApiOperation("向草稿任务清单插入新任务")
    @HttpRequestLog("插入平台 Flow 任务")
    @PostMapping("/drafts/{id}/nodes:insert")
    public FlowGraphVO insertDraftNode(@PathVariable Long id, @RequestBody FlowDraftNodeInsertDTO command) {
        return platformFlowService.insertDraftNode(id, command);
    }

    /**
     * 移除草稿节点。
     *
     * @param id          主键ID
     * @param flowNodeKey 流程节点键参数
     * @param lockVersion lock版本参数
     * @return 结果对象
     */
    @ApiOperation("删除草稿任务")
    @HttpRequestLog("删除平台 Flow 任务")
    @DeleteMapping("/drafts/{id}/nodes/{flowNodeKey}")
    public FlowGraphVO removeDraftNode(@PathVariable Long id, @PathVariable String flowNodeKey,
                                       @RequestParam(required = false) Integer lockVersion) {
        return platformFlowService.removeDraftNode(id, flowNodeKey, lockVersion);
    }

    /**
     * 更新草稿节点条件。
     *
     * @param id          主键ID
     * @param flowNodeKey 流程节点键参数
     * @param command     command参数
     * @return 结果对象
     */
    @ApiOperation("更新草稿任务条件评估器")
    @HttpRequestLog("更新平台 Flow 任务条件")
    @PutMapping("/drafts/{id}/nodes/{flowNodeKey}/condition")
    public FlowGraphVO updateDraftNodeCondition(@PathVariable Long id, @PathVariable String flowNodeKey,
                                                @RequestBody FlowDraftConditionUpdateDTO command) {
        return platformFlowService.updateDraftNodeCondition(id, flowNodeKey,
                command.getConditionEvaluatorId(), command.getLockVersion());
    }

    /**
     * 校验草稿图。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 处理结果
     */
    @ApiOperation("校验待保存的平台 Flow 草稿图")
    @HttpRequestLog("校验平台 Flow 草稿图")
    @PostMapping("/drafts/{id}/graph:validate")
    public FlowDraftGraphValidationResult validateDraftGraph(@PathVariable Long id,
                                                             @RequestBody FlowDraftGraphUpdateDTO graph) {
        return platformFlowService.validateDraftGraph(id, graph);
    }

    /**
     * 预览草稿图Mutation。
     *
     * @param id    主键ID
     * @param graph 图参数
     * @return 处理结果
     */
    @ApiOperation("预检平台 Flow 草稿图变更影响")
    @HttpRequestLog("预检平台 Flow 草稿图变更")
    @PostMapping("/drafts/{id}/graph:preview-mutation")
    public FlowDraftMutationPreview previewDraftGraphMutation(@PathVariable Long id,
                                                              @RequestBody FlowDraftGraphUpdateDTO graph) {
        return platformFlowService.previewDraftGraphMutation(id, graph);
    }

    /**
     * 校验草稿。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    @ApiOperation("校验草稿（返回错误和警告）")
    @HttpRequestLog("校验平台 Flow 草稿")
    @PostMapping("/drafts/{id}/validate")
    public FlowPublishValidator.ValidationResult validateDraft(@PathVariable Long id) {
        return platformFlowService.validateDraft(id);
    }

    /**
     * 删除草稿。
     *
     * @param id 主键ID
     * @return 是否成功
     */
    @ApiOperation("删除草稿及其 Execution 步骤")
    @HttpRequestLog("删除平台 Flow 草稿")
    @DeleteMapping("/drafts/{id}")
    public Boolean deleteDraft(@PathVariable Long id) {
        return platformFlowService.deleteDraft(id);
    }

    /**
     * 发布草稿。
     *
     * @param id          主键ID
     * @param lockVersion lock版本参数
     * @return 键值对结果
     */
    @ApiOperation("发布草稿，原子切换当前版本")
    @HttpRequestLog("发布平台 Flow 草稿")
    @PostMapping("/drafts/{id}/publish")
    @SensitiveOperationGuarded("PLATFORM_FLOW_PUBLISH")
    @AdminPermission("platform:admin")
    public Map<String, Object> publishDraft(@PathVariable Long id, @RequestParam(required = false) Integer lockVersion) {
        // 廉价校验前置：id 非空在证据消费前确认；草稿存在性/DRAFT-only/lockVersion 校验在服务内（消费后失败=重新验证，已记录）。
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("id", String.valueOf(id));
        params.put("lockVersion", lockVersion == null ? "" : String.valueOf(lockVersion));
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.PLATFORM_FLOW_PUBLISH, String.valueOf(id), params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> platformFlowService.publishDraft(id, lockVersion));
    }

    /**
     * 退役版本。
     *
     * @param flowKey 流程键参数
     * @param version 版本号
     * @return 是否成功
     */
    @ApiOperation("退役非当前版本")
    @HttpRequestLog("退役平台 Flow 版本")
    @PostMapping("/{flowKey}/versions/{version}/retire")
    @SensitiveOperationGuarded("PLATFORM_FLOW_RETIRE")
    @AdminPermission("platform:admin")
    public Boolean retireVersion(@PathVariable String flowKey, @PathVariable Integer version) {
        // 廉价校验前置：flowKey/version 非空在证据消费前确认；存在性与当前发布版本禁退役校验在服务内（消费后失败=重新验证，已记录）。
        java.util.Map<String, String> params = new java.util.LinkedHashMap<>();
        params.put("flowKey", flowKey);
        params.put("version", String.valueOf(version));
        SensitiveOperationExecutionTicket ticket = sensitiveOperationGuard.requireExecutionPermission(
                SensitiveOperationGuardPort.PLATFORM_FLOW_RETIRE, flowKey, params);
        return sensitiveOperationGuard.executeAndReport(ticket, () -> platformFlowService.retireVersion(flowKey, version));
    }

}
