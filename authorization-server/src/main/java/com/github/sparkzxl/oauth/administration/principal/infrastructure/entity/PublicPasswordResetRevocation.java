package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * 密码重置撤销待办；联合主键 (tenant_id, flow_id) 仅通过完整键专用 Mapper 访问。
 * MyBatis-Plus 的 @TableId 仅表达单字段主键，此处不指定单字段，无原始账号或凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Getter
@Setter
@TableName("sys_public_password_reset_revocation")
@ApiModel(value = "PublicPasswordResetRevocation对象", description = "密码重置撤销待办")
public class PublicPasswordResetRevocation {
    /**
     * 可信租户标识。
     */
    @ApiModelProperty("租户标识")
    @TableField("tenant_id")
    private String tenantId;
    /**
     * 固定重置流程 UUID。
     */
    @ApiModelProperty("重置流程标识")
    @TableField("flow_id")
    private String flowId;
    /**
     * 固定内部主体。
     */
    @ApiModelProperty("内部主体标识")
    @TableField("subject_id")
    private Long subjectId;
    /**
     * 此次改密提交后的用户版本。
     */
    @ApiModelProperty("改密后的用户版本")
    @TableField("credential_version")
    private int credentialVersion;
    /** 原始改密事务固定的独立凭据世代；历史待办为空，禁止重新绑定。 */
    @ApiModelProperty("改密后凭据世代号")
    @TableField("credential_generation")
    private Long credentialGeneration;
    /**
     * 待办状态，只有适配器确认并持有有效认领才可完成。
     */
    @ApiModelProperty("待办状态")
    @TableField("status")
    private String status;
    /**
     * UTC Unix 毫秒。
     */
    @ApiModelProperty("创建时间（UTC毫秒）")
    @TableField("created_at")
    private long createdAt;
    /**
     * 已消耗的认领次数，崩溃不退还。
     */
    @ApiModelProperty("已认领次数")
    @TableField("attempt_count")
    private int attemptCount;
    /**
     * 数据库认领版本，过期执行者不能写入结果。
     */
    @ApiModelProperty("数据库认领版本")
    @TableField("claim_version")
    private long claimVersion;
    /**
     * 认领截止时间，UTC Unix 毫秒。
     */
    @ApiModelProperty("认领截止时间（UTC毫秒）")
    @TableField("lease_expires_at")
    private long leaseExpiresAt;
    /**
     * 下次可重试时间，UTC Unix 毫秒。
     */
    @ApiModelProperty("下次重试时间（UTC毫秒）")
    @TableField("next_attempt_at")
    private long nextAttemptAt;
    /**
     * 最后状态变更时间，UTC Unix 毫秒。
     */
    @ApiModelProperty("更新时间（UTC毫秒）")
    @TableField("updated_at")
    private long updatedAt;
    /**
     * 固定失败分类，不持久化异常正文。
     */
    @ApiModelProperty("失败分类")
    @TableField("failure_code")
    private String failureCode;
    /**
     * 撤销确认完成时间，UTC Unix 毫秒。
     */
    @ApiModelProperty("撤销确认时间（UTC毫秒）")
    @TableField("completed_at")
    private Long completedAt;
}
