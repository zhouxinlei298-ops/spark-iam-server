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
 * 应用客户端配置
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-04-26
 */
@Getter
@Setter
@Accessors(chain = true)
@TableName("sys_application_client")
@ApiModel(value = "ApplicationClient对象", description = "应用客户端配置")
public class ApplicationClient implements Serializable {

    private static final long serialVersionUID = 6027282043645529386L;
    @ApiModelProperty("主键ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("租户id")
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private String tenantId;

    @ApiModelProperty("应用ID")
    @TableField("app_id")
    private String appId;

    @ApiModelProperty("协议类型")
    @TableField("protocol")
    @EnrichField(ref = "protocolName", loader = EnrichConstant.DICT_BEAN_NAME, dictType = "protocol")
    private String protocol;

    @ApiModelProperty("协议类型名称")
    @TableField(exist = false)
    private String protocolName;

    @ApiModelProperty("授权后重定向的URI")
    @TableField("redirect_uri")
    private String redirectUri;

    @ApiModelProperty("成功注销后回调url")
    @TableField("logout_redirect_uri")
    private String logoutRedirectUri;

    @ApiModelProperty("应用程序的状态，当它为false时，不允许登录")
    @TableField("available")
    private Boolean available;

    @ApiModelProperty("应用描述")
    @TableField("description")
    private String description;

    @ApiModelProperty("授予应用程序的权限范围，用空格分隔，例如:' openid email phone '")
    @TableField("scopes")
    private String scopes;

    @ApiModelProperty("授予应用程序的授权类型，用空格分隔")
    @TableField("grant_types")
    private String grantTypes;

    @ApiModelProperty("应用程序授予的响应类型字典")
    @TableField("response_type_code")
    private String responseTypeCode;

    @ApiModelProperty("应用程序授予的响应类型，用空格分隔，例如：code,token,id_token,id_token_token,code_id_token,code_token,code_id_token_token")
    @TableField("response_types")
    private String responseTypes;

    @ApiModelProperty("当autoApprove为true时，将自动批准授权(不显示确认授权的页面)。")
    @TableField("auto_approve")
    private Boolean autoApprove;

    @ApiModelProperty("是否开启PKCE模式（0.不开启，1.开启）")
    @TableField("enable_pkce")
    private Boolean enablePkce;

    @ApiModelProperty("PKCE挑战码的加密方法")
    @TableField("code_challenge_method")
    private String codeChallengeMethod;

    @ApiModelProperty("是否限制用户登录（0.不开启，1.开启）")
    @TableField("is_restrict_login")
    private Boolean isRestrictLogin;

    @ApiModelProperty("删除状态（0：未删除，1：删除）")
    @TableField("is_delete")
    @TableLogic
    private Boolean isDelete;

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
