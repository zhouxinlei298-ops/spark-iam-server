package com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.github.sparkzxl.mybatis.enrich.EnrichField;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.EnrichConstant;

/**
 * <p>
 * 应用信息
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-05-05
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application")
@ApiModel(value = "Application对象", description = "应用信息")
public class Application implements Serializable {

    private static final long serialVersionUID = -8004962181732994481L;
    @ApiModelProperty(value = "主键ID", example = "1")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    /**
     * 当前有效客户端密钥的明文镜像（ADR-0018）：仅供详情页展示与附件下载，不参与认证；
     * 认证事实源是 {@code sys_application_client_secret.secret_hash}。
     */
    @ApiModelProperty("当前有效客户端密钥的明文镜像（仅展示/下载，不参与认证）")
    @TableField("app_secret")
    private String appSecret;

    @ApiModelProperty("应用名称")
    @TableField("app_name")
    private String appName;

    @ApiModelProperty("应用地址")
    @TableField("app_url")
    private String appUrl;

    @ApiModelProperty("应用图标地址")
    @TableField("icon")
    private String icon;

    @ApiModelProperty("应用类型 SERVER:服务应用;APP:手机应用;PC:PC网页应用;WAP:手机网页应用")
    @TableField("app_type")
    @EnrichField(ref = "appTypeName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "applicationType")
    private String appType;

    @ApiModelProperty("应用类型名称")
    @TableField(exist = false)
    private String appTypeName;

    @ApiModelProperty("应用简介")
    @TableField("describe_")
    private String describe;

    @ApiModelProperty("状态 0禁用,1启用")
    @TableField("status")
    private Boolean status;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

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
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;
}
