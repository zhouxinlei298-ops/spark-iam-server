package com.github.sparkzxl.oauth.administration.platform.infrastructure.entity;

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
 * 登录日志
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_login_log")
@ApiModel(value = "LoginLog对象", description = "登录日志")
public class LoginLog implements Serializable {

    private static final long serialVersionUID = 1170501033343359735L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("登录IP")
    @TableField(value = "request_ip")
    private String requestIp;

    @ApiModelProperty("登录人ID")
    @TableField(value = "user_id")
    private Long userId;

    @ApiModelProperty("登录人姓名")
    @TableField(value = "user_name", condition = SqlCondition.LIKE_RIGHT)
    private String userName;

    @ApiModelProperty("登录人账号")
    @TableField(value = "account")
    private String account;

    @ApiModelProperty("登录描述")
    @TableField(value = "description")
    private String description;

    @ApiModelProperty("登录时间")
    @TableField(value = "login_date")
    private LocalDateTime loginDate;

    @ApiModelProperty("浏览器请求头")
    @TableField(value = "ua")
    private String ua;

    @ApiModelProperty("浏览器名称")
    @TableField(value = "browser")
    private String browser;

    @ApiModelProperty("浏览器版本")
    @TableField(value = "browser_version")
    private String browserVersion;

    @ApiModelProperty("操作系统")
    @TableField(value = "operating_system")
    private String operatingSystem;

    @ApiModelProperty("登录地点")
    @TableField(value = "location")
    private String location;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField(value = "status")
    private Boolean status;

    @ApiModelProperty("创建人id")
    @TableField(value = "created_by", fill = FieldFill.INSERT)
    private Long createdBy;

    @ApiModelProperty("创建时间")
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @ApiModelProperty("更新人id")
    @TableField(value = "updated_by", fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @ApiModelProperty("更新时间")
    @TableField(value = "updated_at")
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;


}
