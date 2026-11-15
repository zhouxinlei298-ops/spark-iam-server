package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * 同库操作记录持久化实体；敏感比较材料禁止生成 toString。
 * 联合主键 (tenant_id, purpose, flow_id) 只通过完整键专用 Mapper 方法访问。
 * MyBatis-Plus 的 @TableId 仅表达单字段主键，此处不指定单字段，禁止使用通用单主键 CRUD。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Getter
@Setter
@TableName("sys_public_account_operation")
@ApiModel(value = "PublicAccountOperation对象", description = "公开账号操作记录")
public class PublicAccountOperation {
    /**
     * 可信租户标识。
     */
    @ApiModelProperty("租户标识")
    @TableField("tenant_id")
    private String tenantId;
    /**
     * 入口用途。
     */
    @ApiModelProperty("入口用途")
    @TableField("purpose")
    private String purpose;
    /**
     * 流程唯一标识。
     */
    @ApiModelProperty("流程标识")
    @TableField("flow_id")
    private String flowId;
    /**
     * 操作状态。
     */
    @ApiModelProperty("操作状态")
    @TableField("status")
    private String status;
    /**
     * 事务执行版本。
     */
    @ApiModelProperty("事务执行版本")
    @TableField("execution_version")
    private long executionVersion;
    /**
     * 请求比较算法版本。
     */
    @ApiModelProperty("请求比较算法版本")
    @TableField("verifier_version")
    private String verifierVersion;
    /**
     * 敏感随机盐 Base64。
     */
    @ApiModelProperty(value = "请求比较盐（Base64）", hidden = true)
    @TableField("verifier_salt")
    private String verifierSalt;
    /**
     * 敏感请求比较值 Base64。
     */
    @ApiModelProperty(value = "请求比较值（Base64）", hidden = true)
    @TableField("request_verifier")
    private String requestVerifier;
    /**
     * 提交结果对应用户。
     */
    @ApiModelProperty("结果主体标识")
    @TableField("subject_id")
    private Long subjectId;
    /**
     * 最小结果分类。
     */
    @ApiModelProperty("结果分类")
    @TableField("result_code")
    private String resultCode;
    /**
     * 创建时间 UTC 毫秒。
     */
    @ApiModelProperty("创建时间（UTC毫秒）")
    @TableField("created_at")
    private long createdAt;
    /**
     * 更新时间 UTC 毫秒。
     */
    @ApiModelProperty("更新时间（UTC毫秒）")
    @TableField("updated_at")
    private long updatedAt;
    /**
     * 固定截止时间 UTC 毫秒。
     */
    @ApiModelProperty("固定截止时间（UTC毫秒）")
    @TableField("hard_expires_at")
    private long hardExpiresAt;
}
