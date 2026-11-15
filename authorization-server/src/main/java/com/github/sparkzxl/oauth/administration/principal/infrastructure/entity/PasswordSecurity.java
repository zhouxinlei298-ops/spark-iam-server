package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

/**
 * <p>
 * 密码安全配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_password_security")
@ApiModel(value = "PasswordSecurity对象", description = "密码安全配置")
public class PasswordSecurity implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("密码安全策略编码")
    @TableField("code")
    private String code;

    @ApiModelProperty("密码安全策略名称")
    @TableField("name")
    private String name;

    @ApiModelProperty("主体类型：1.全部，2.用户，3.组织，4.角色")
    @TableField("subject_type")
    private Integer subjectType;

    @ApiModelProperty("密码强度检测：0.不检测，1.检测")
    @TableField("strength_check")
    private Boolean strengthCheck;

    @ApiModelProperty("密码强度表达式")
    @TableField("strength_pattern_regexp")
    private String strengthPatternRegexp;

    @ApiModelProperty("密码有效天数：-1.永不过期")
    @TableField("expire_days")
    private Integer expireDays;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("更新时间")
    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @ApiModelProperty("更新人id")
    @TableField("updated_by")
    private Long updatedBy;
}
