package com.github.sparkzxl.oauth.iam.authorization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 登录交互中的执行组运行期状态。
 *
 * <p>状态由服务端核心引擎的 {@code GroupPlanner} 计算并持久化，展示编码
 * （{@code GROUP_STARTED}/{@code GROUP_COMPLETED}/{@code SKIPPED_CONDITION}/
 * {@code SKIPPED_ALTERNATIVE}/{@code ALTERNATIVE_EXHAUSTED}）也由服务端判定；
 * 前端与模拟器只消费，不在浏览器端重新推导组语义。</p>
 *
 * <p>只包含公开字段：组键、状态、跳过原因、当前成员、尝试次数、条件结果与定义版本/摘要，
 * 不含任何 proof 或凭据材料。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
@Data
@Accessors(chain = true)
@ApiModel(value = "LoginFlowGroupStateVO", description = "登录交互执行组运行期状态")
public class LoginFlowGroupStateVO implements Serializable {

    private static final long serialVersionUID = 4077106439153023118L;

    @ApiModelProperty("执行组稳定键")
    private String groupKey;

    @ApiModelProperty("引擎组状态：STARTED/COMPLETED/SKIPPED/ALTERNATIVE_EXHAUSTED")
    private String status;

    @ApiModelProperty("展示编码：GROUP_STARTED/GROUP_COMPLETED/GROUP_SKIPPED/SKIPPED_CONDITION/SKIPPED_ALTERNATIVE/ALTERNATIVE_EXHAUSTED")
    private String displayStatus;

    @ApiModelProperty("跳过原因：condition/alternative；未跳过时为空")
    private String skipReason;

    @ApiModelProperty("当前选定或最终成功的成员执行键")
    private String selectedExecutionKey;

    @ApiModelProperty("组内下一个待尝试成员下标")
    private Integer nextExecutionIndex;

    @ApiModelProperty("组内已尝试次数")
    private Integer attemptCount;

    @ApiModelProperty("组级条件的一次性评估结果")
    private Boolean conditionResult;

    @ApiModelProperty("组级条件评估时间")
    private String conditionEvaluatedAt;

    @ApiModelProperty("产生该状态的 Flow 定义版本")
    private Integer definitionVersion;

    @ApiModelProperty("产生该状态的 Flow 定义摘要")
    private String definitionHash;

    @ApiModelProperty("Flow 发布版本号")
    private Integer flowVersion;

    @ApiModelProperty("状态更新时间")
    private String updatedAt;

    /**
     * 由服务端投影的中性字段映射构造展示模型。
     *
     * @param source 组状态字段映射；为 {@code null} 时返回 {@code null}
     * @return 组状态展示模型
     */
    public static LoginFlowGroupStateVO from(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        return new LoginFlowGroupStateVO()
                .setGroupKey(string(source.get("groupKey")))
                .setStatus(string(source.get("status")))
                .setDisplayStatus(string(source.get("displayStatus")))
                .setSkipReason(string(source.get("skipReason")))
                .setSelectedExecutionKey(string(source.get("selectedExecutionKey")))
                .setNextExecutionIndex(integer(source.get("nextExecutionIndex")))
                .setAttemptCount(integer(source.get("attemptCount")))
                .setConditionResult(bool(source.get("conditionResult")))
                .setConditionEvaluatedAt(string(source.get("conditionEvaluatedAt")))
                .setDefinitionVersion(integer(source.get("definitionVersion")))
                .setDefinitionHash(string(source.get("definitionHash")))
                .setFlowVersion(integer(source.get("flowVersion")))
                .setUpdatedAt(string(source.get("updatedAt")));
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer integer(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    private static Boolean bool(Object value) {
        return value instanceof Boolean ? (Boolean) value : null;
    }
}
